package com.moviclub.app.core.data.repository

import android.content.Context
import androidx.room.withTransaction
import androidx.work.WorkManager
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.moviclub.app.core.data.local.MoviClubDatabase
import com.moviclub.app.core.data.local.dao.SocialCacheDao
import com.moviclub.app.core.data.local.dao.UserDao
import com.moviclub.app.core.data.local.dao.WorkoutDao
import com.moviclub.app.core.data.local.entity.UserProfileEntity
import com.moviclub.app.core.data.local.prefs.UserPreferencesDataStore
import com.moviclub.app.core.data.mapper.defaultModalityEntities
import com.moviclub.app.core.data.mapper.toCachedFriendEntity
import com.moviclub.app.core.data.mapper.toCachedGroupEntity
import com.moviclub.app.core.data.mapper.toDomain
import com.moviclub.app.core.data.mapper.toDto
import com.moviclub.app.core.data.mapper.toEntity
import com.moviclub.app.core.data.mapper.toModalityEntities
import com.moviclub.app.core.data.remote.GoogleAuthClient
import com.moviclub.app.core.data.remote.dto.GroupDto
import com.moviclub.app.core.data.remote.dto.UserMonthlyHistoryDto
import com.moviclub.app.core.data.remote.dto.UserProfileDto
import com.moviclub.app.core.data.remote.dto.UsernameLookupDto
import com.moviclub.app.core.data.remote.dto.WorkoutDto
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.AuthSessionResult
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.UserProfile
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.util.DateTimeKeys
import com.moviclub.app.core.util.DispatcherProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/** Exceção de domínio disparada quando a transação de onboarding encontra `@username` já reservado por outro `uid`. */
class UsernameAlreadyTakenException(
    message: String = "Este @username já está em uso. Escolha outro."
) : IllegalStateException(message)

/**
 * Contrato de autenticação, resolução de sessão offline-first, reserva de `@username` e logout.
 */
interface AuthRepository {
    val currentUserUid: String?
    fun observeCurrentUserProfile(): Flow<UserProfile?>
    fun observePendingSyncCount(): Flow<Int>
    suspend fun getPendingSyncCount(): Int
    suspend fun resolveSession(): AuthSessionResult
    suspend fun signInWithGoogleIdToken(
        idToken: String,
        onRestoringExistingAccount: () -> Unit = {}
    ): Result<AuthSessionResult>
    suspend fun checkUsernameAvailability(username: String): Result<Boolean>
    suspend fun completeOnboarding(
        displayName: String,
        username: String,
        weeklyGoalType: WeeklyGoalType,
        weeklyGoalTarget: Int
    ): Result<UserProfile>
    suspend fun signOut()
}

private sealed interface RemoteProfileFetchResult {
    data class Found(val dto: UserProfileDto) : RemoteProfileFetchResult
    data object NotFound : RemoteProfileFetchResult
    data class Error(val message: String) : RemoteProfileFetchResult
}

/**
 * Implementação de [AuthRepository] integrando [FirebaseAuth], [FirebaseFirestore],
 * [GoogleAuthClient] e o banco local Room ([MoviClubDatabase]).
 *
 * Responsabilidades principais:
 * - Decidir na abertura do app ([resolveSession]) entre sessão offline pronta, restauração
 *   remota, onboarding pendente ou tela de login.
 * - Garantir unicidade global de `@username` via transação Firestore em `usernames/{username}` + `users/{uid}`.
 * - Hidratar Room (perfil, modalidades, histórico mensal, últimos 50 treinos, amigos e grupos)
 *   ao entrar em um novo dispositivo.
 */
@Singleton
class AuthRepositoryImpl @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val googleAuthClient: GoogleAuthClient,
    private val database: MoviClubDatabase,
    private val userDao: UserDao,
    private val workoutDao: WorkoutDao,
    private val socialCacheDao: SocialCacheDao,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val networkMonitor: NetworkMonitor,
    private val dispatchers: DispatcherProvider
) : AuthRepository {

    override val currentUserUid: String?
        get() = firebaseAuth.currentUser?.uid

    /**
     * Observa reativamente o perfil completo a partir do Room usando `activeUid` do DataStore
     * (com fallback para `firebaseAuth.currentUser?.uid`), evitando leituras de rede na UI.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeCurrentUserProfile(): Flow<UserProfile?> =
        preferencesDataStore.activeUid.flatMapLatest { activeUid ->
            val resolvedUid = activeUid ?: firebaseAuth.currentUser?.uid
            if (resolvedUid.isNullOrBlank()) {
                flowOf(null)
            } else {
                combine(
                    userDao.observeProfile(resolvedUid),
                    userDao.observeModalityProgress(resolvedUid)
                ) { profileEntity, modalityList ->
                    profileEntity?.toDomain(modalityList)
                }
            }
        }

    override fun observePendingSyncCount(): Flow<Int> = workoutDao.observePendingSyncCount()

    override suspend fun getPendingSyncCount(): Int = withContext(dispatchers.io) {
        workoutDao.getPendingSyncCount()
    }

    /**
     * Resolve o estado inicial da sessão no cold start seguindo a política offline-first:
     * 1. Sem `firebaseUser`: limpa `activeUid` e retorna [AuthSessionResult.Unauthenticated].
     * 2. Com `localProfile` completo no Room: autentica imediatamente offline e sinaliza se há
     *    treino interrompido (`RECORDING`/`PAUSED`) para recuperação.
     * 3. Com `localProfile` incompleto (ou ausente): consulta `users/{uid}` no Firestore caso
     *    haja rede; se não existir documento remoto, cria sessão local inicial para onboarding.
     */
    override suspend fun resolveSession(): AuthSessionResult = withContext(dispatchers.io) {
        val firebaseUser = firebaseAuth.currentUser
        if (firebaseUser == null) {
            preferencesDataStore.setActiveUid(null)
            return@withContext AuthSessionResult.Unauthenticated
        }

        val uid = firebaseUser.uid
        clearRoomIfDifferentUser(uid)
        preferencesDataStore.setActiveUid(uid)

        val localProfile = userDao.getProfile(uid)
        if (localProfile != null) {
            val localModalities = userDao.getModalityProgress(uid)
            val domainProfile = localProfile.toDomain(localModalities)
            if (domainProfile.isOnboardingCompleted) {
                val hasInterrupted = workoutDao.getActiveOrInterruptedWorkout(uid) != null
                return@withContext AuthSessionResult.AuthenticatedComplete(
                    userProfile = domainProfile,
                    hasInterruptedWorkout = hasInterrupted
                )
            }

            if (networkMonitor.isCurrentlyOnline()) {
                when (val remote = fetchRemoteProfile(uid)) {
                    is RemoteProfileFetchResult.Found -> {
                        return@withContext persistRemoteUserToRoom(uid, remote.dto)
                    }

                    RemoteProfileFetchResult.NotFound,
                    is RemoteProfileFetchResult.Error -> {
                        return@withContext AuthSessionResult.NeedsOnboarding(domainProfile)
                    }
                }
            }
            return@withContext AuthSessionResult.NeedsOnboarding(domainProfile)
        }

        if (!networkMonitor.isCurrentlyOnline()) {
            return@withContext AuthSessionResult.OfflineOrError(
                "Conecte-se à internet para carregar seu perfil."
            )
        }

        when (val remote = fetchRemoteProfile(uid)) {
            is RemoteProfileFetchResult.Found -> persistRemoteUserToRoom(uid, remote.dto)
            RemoteProfileFetchResult.NotFound -> {
                val createdLocal = createInitialLocalSession(firebaseUser)
                AuthSessionResult.NeedsOnboarding(createdLocal)
            }

            is RemoteProfileFetchResult.Error -> {
                AuthSessionResult.OfflineOrError(remote.message)
            }
        }
    }

    /**
     * Autentica no [FirebaseAuth] com o `idToken` do Google e verifica `users/{uid}` no Firestore.
     *
     * Caso o login no FirebaseAuth suceda mas a leitura inicial no Firestore falhe ou seja
     * cancelada, [rollbackPartialSignIn] desfaz a sessão parcial para não deixar usuário preso
     * sem perfil carregado.
     */
    override suspend fun signInWithGoogleIdToken(
        idToken: String,
        onRestoringExistingAccount: () -> Unit
    ): Result<AuthSessionResult> = withContext(dispatchers.io) {
        if (!networkMonitor.isCurrentlyOnline()) {
            return@withContext Result.failure(
                IllegalStateException("Sem conexão com a internet para login inicial.")
            )
        }

        var signedInToFirebase = false
        try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = firebaseAuth.signInWithCredential(credential).await()
            val firebaseUser = authResult.user
                ?: return@withContext Result.failure(
                    IllegalStateException("Não foi possível obter os dados da conta Google.")
                )
            signedInToFirebase = true

            val remoteDoc = firestore.collection(USERS_COLLECTION)
                .document(firebaseUser.uid)
                .get()
                .await()

            clearRoomIfDifferentUser(firebaseUser.uid)
            preferencesDataStore.setActiveUid(firebaseUser.uid)

            val sessionResult = if (remoteDoc.exists()) {
                withContext(dispatchers.main) {
                    onRestoringExistingAccount()
                }
                val dto = remoteDoc.toObject(UserProfileDto::class.java)
                if (dto != null) {
                    persistRemoteUserToRoom(firebaseUser.uid, dto)
                } else {
                    AuthSessionResult.NeedsOnboarding(createInitialLocalSession(firebaseUser))
                }
            } else {
                val initialProfile = createInitialLocalSession(firebaseUser)
                AuthSessionResult.NeedsOnboarding(initialProfile)
            }

            Result.success(sessionResult)
        } catch (e: CancellationException) {
            if (signedInToFirebase) {
                rollbackPartialSignIn()
            }
            throw e
        } catch (_: FirebaseNetworkException) {
            if (signedInToFirebase) rollbackPartialSignIn()
            Result.failure(
                IllegalStateException("Sem conexão com a internet para login inicial.")
            )
        } catch (e: FirebaseFirestoreException) {
            if (signedInToFirebase) rollbackPartialSignIn()
            Result.failure(IllegalStateException(mapFirestoreErrorToPortuguese(e)))
        } catch (_: FirebaseAuthException) {
            Result.failure(
                IllegalStateException("Falha na autenticação com o Google. Tente novamente.")
            )
        } catch (e: Exception) {
            if (signedInToFirebase) rollbackPartialSignIn()
            val isOfflineMessage = e.message?.contains("offline", ignoreCase = true) == true
            Result.failure(
                IllegalStateException(
                    if (isOfflineMessage) {
                        "Sem conexão com a internet para acessar seus dados. Verifique sua rede e tente novamente."
                    } else {
                        "Falha ao autenticar com o Google. Tente novamente."
                    }
                )
            )
        }
    }

    override suspend fun checkUsernameAvailability(username: String): Result<Boolean> =
        withContext(dispatchers.io) {
            val normalized = normalizeUsername(username)
            if (!GameRules.USERNAME_REGEX.matches(normalized)) {
                return@withContext Result.success(false)
            }
            if (!networkMonitor.isCurrentlyOnline()) {
                return@withContext Result.failure(
                    IllegalStateException("Sem conexão para verificar disponibilidade do @username.")
                )
            }

            try {
                val snapshot = firestore.collection(USERNAMES_COLLECTION)
                    .document(normalized)
                    .get()
                    .await()

                val currentUid = firebaseAuth.currentUser?.uid
                val isAvailable = !snapshot.exists() ||
                    (currentUid != null && snapshot.getString("uid") == currentUid)
                Result.success(isAvailable)
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseFirestoreException) {
                Result.failure(IllegalStateException(mapFirestoreErrorToPortuguese(e)))
            } catch (_: Exception) {
                Result.failure(
                    IllegalStateException("Não foi possível verificar o @username agora. Tente novamente.")
                )
            }
        }

    /**
     * Conclui o onboarding reservando atomicamente o `@username` e criando/atualizando o perfil.
     *
     * Executa uma transação no Firestore antes de persistir no Room:
     * - Lê `usernames/{normalizedUsername}`; se já pertencer a outro `uid`, aborta com
     *   [UsernameAlreadyTakenException].
     * - Grava `usernames/{normalizedUsername}` (se novo) e `users/{uid}` na mesma transação.
     * - Só após confirmação remota persiste `user_profile` + `modality_progress` no Room e
     *   define `activeUid` no DataStore.
     */
    override suspend fun completeOnboarding(
        displayName: String,
        username: String,
        weeklyGoalType: WeeklyGoalType,
        weeklyGoalTarget: Int
    ): Result<UserProfile> = withContext(dispatchers.io) {
        val firebaseUser = firebaseAuth.currentUser
            ?: return@withContext Result.failure(
                IllegalStateException("Sessão expirada. Faça login novamente com sua conta Google.")
            )

        val cleanedDisplayName = displayName.trim()
        if (cleanedDisplayName.length !in GameRules.DISPLAY_NAME_MIN_LENGTH..GameRules.DISPLAY_NAME_MAX_LENGTH) {
            return@withContext Result.failure(
                IllegalStateException(
                    "O nome deve ter entre ${GameRules.DISPLAY_NAME_MIN_LENGTH} e ${GameRules.DISPLAY_NAME_MAX_LENGTH} caracteres."
                )
            )
        }

        val normalizedUsername = normalizeUsername(username)
        if (!GameRules.USERNAME_REGEX.matches(normalizedUsername)) {
            return@withContext Result.failure(
                IllegalStateException(
                    "Use de 3 a 20 caracteres com letras minúsculas, números ou underline (_)."
                )
            )
        }

        if (weeklyGoalTarget <= 0) {
            return@withContext Result.failure(
                IllegalStateException("Escolha uma meta semanal válida.")
            )
        }

        if (!networkMonitor.isCurrentlyOnline()) {
            return@withContext Result.failure(
                IllegalStateException("Conecte-se à internet para reservar seu @username e concluir o cadastro.")
            )
        }

        val uid = firebaseUser.uid
        val now = System.currentTimeMillis()
        val existingLocal = userDao.getProfile(uid)
        val createdAt = existingLocal?.createdAt ?: now
        val monthKey = DateTimeKeys.currentMonthKey()

        val profileEntity = UserProfileEntity(
            uid = uid,
            displayName = cleanedDisplayName,
            username = normalizedUsername,
            photoUrl = firebaseUser.photoUrl?.toString() ?: existingLocal?.photoUrl,
            profileScore = existingLocal?.profileScore ?: 0,
            currentStreak = existingLocal?.currentStreak ?: 0,
            bestStreak = existingLocal?.bestStreak ?: 0,
            lastWorkoutDate = existingLocal?.lastWorkoutDate,
            weeklyGoalType = weeklyGoalType.name,
            weeklyGoalTarget = weeklyGoalTarget,
            lastWeeklyBonusWeekKey = existingLocal?.lastWeeklyBonusWeekKey,
            currentMonthKey = monthKey,
            currentMonthPoints = existingLocal?.currentMonthPoints ?: 0,
            currentLeague = existingLocal?.currentLeague ?: League.BRONZE.name,
            totalWorkouts = existingLocal?.totalWorkouts ?: 0,
            totalPoints = existingLocal?.totalPoints ?: 0L,
            totalActiveMinutes = existingLocal?.totalActiveMinutes ?: 0L,
            isPublicRanking = existingLocal?.isPublicRanking ?: true,
            createdAt = createdAt,
            updatedAt = now
        )

        val existingModalities = userDao.getModalityProgress(uid)
        val modalityEntities = if (existingModalities.size == 3) {
            existingModalities
        } else {
            defaultModalityEntities(uid)
        }

        val userDto = profileEntity.toDto(modalityEntities)
        val usernameLookupDto = UsernameLookupDto(
            uid = uid,
            createdAt = Timestamp(Date(now))
        )

        val usernameRef = firestore.collection(USERNAMES_COLLECTION).document(normalizedUsername)
        val userRef = firestore.collection(USERS_COLLECTION).document(uid)

        try {
            firestore.runTransaction { transaction ->
                val usernameSnapshot = transaction.get(usernameRef)
                if (usernameSnapshot.exists() && usernameSnapshot.getString("uid") != uid) {
                    throw UsernameAlreadyTakenException()
                }
                if (!usernameSnapshot.exists()) {
                    transaction.set(usernameRef, usernameLookupDto)
                }
                transaction.set(userRef, userDto)
            }.await()

            database.withTransaction {
                userDao.upsertProfile(profileEntity)
                userDao.upsertModalityProgress(modalityEntities)
            }
            preferencesDataStore.setActiveUid(uid)

            Result.success(profileEntity.toDomain(modalityEntities))
        } catch (e: CancellationException) {
            throw e
        } catch (e: UsernameAlreadyTakenException) {
            Result.failure(e)
        } catch (e: FirebaseFirestoreException) {
            val takenCause = e.cause as? UsernameAlreadyTakenException
            if (takenCause != null) {
                Result.failure(takenCause)
            } else {
                Result.failure(IllegalStateException(mapFirestoreErrorToPortuguese(e)))
            }
        } catch (e: Exception) {
            val takenCause = e.cause as? UsernameAlreadyTakenException
            if (takenCause != null) {
                Result.failure(takenCause)
            } else {
                Result.failure(
                    IllegalStateException("Não foi possível concluir seu cadastro agora. Tente novamente.")
                )
            }
        }
    }

    /**
     * Encerra a sessão completa em ordem segura: cancela workers pendentes no WorkManager,
     * limpa estado do Credential Manager, faz sign-out no FirebaseAuth e apaga tabelas/chaves locais.
     */
    override suspend fun signOut() = withContext(dispatchers.io) {
        runCatching { WorkManager.getInstance(appContext).cancelAllWork() }
        googleAuthClient.clearCredentialState()
        firebaseAuth.signOut()
        database.clearAllTables()
        preferencesDataStore.clearSessionData()
    }

    private suspend fun rollbackPartialSignIn() {
        runCatching { firebaseAuth.signOut() }
        runCatching { googleAuthClient.clearCredentialState() }
        runCatching { preferencesDataStore.setActiveUid(null) }
    }

    /**
     * Evita vazamento de dados entre contas no mesmo aparelho: limpa o Room se o `uid` recém
     * autenticado divergir do `activeUid` salvo no DataStore ou de qualquer perfil em `user_profile`.
     */
    private suspend fun clearRoomIfDifferentUser(incomingUid: String) {
        val previousActiveUid = preferencesDataStore.getActiveUid()
        val storedRoomUid = userDao.getAnyStoredUid()
        val hasDifferentPrefUser = !previousActiveUid.isNullOrBlank() && previousActiveUid != incomingUid
        val hasDifferentRoomUser = !storedRoomUid.isNullOrBlank() && storedRoomUid != incomingUid
        if (hasDifferentPrefUser || hasDifferentRoomUser) {
            database.clearAllTables()
        }
    }

    private suspend fun fetchRemoteProfile(uid: String): RemoteProfileFetchResult {
        return try {
            val snapshot = firestore.collection(USERS_COLLECTION)
                .document(uid)
                .get()
                .await()

            if (!snapshot.exists()) {
                RemoteProfileFetchResult.NotFound
            } else {
                val dto = snapshot.toObject(UserProfileDto::class.java)
                if (dto != null) {
                    RemoteProfileFetchResult.Found(dto)
                } else {
                    RemoteProfileFetchResult.Error(
                        "Não foi possível interpretar os dados do perfil no servidor."
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            RemoteProfileFetchResult.Error(mapFirestoreErrorToPortuguese(e))
        } catch (_: FirebaseNetworkException) {
            RemoteProfileFetchResult.Error("Conecte-se à internet para carregar seu perfil.")
        } catch (_: Exception) {
            RemoteProfileFetchResult.Error(
                "Não foi possível carregar seu perfil no servidor. Tente novamente."
            )
        }
    }

    /**
     * Hidrata o Room com os dados remotos de um usuário existente.
     *
     * Perfil e modalidades são gravados de forma transacional; histórico mensal, últimos 50 treinos,
     * amigos e grupos são restaurados de forma best-effort (não bloqueiam o login caso falhem).
     */
    private suspend fun persistRemoteUserToRoom(
        uid: String,
        dto: UserProfileDto
    ): AuthSessionResult {
        val profileEntity = dto.toEntity(fallbackUid = uid)
        val modalityEntities = dto.toModalityEntities(fallbackUid = uid)

        database.withTransaction {
            userDao.upsertProfile(profileEntity)
            userDao.upsertModalityProgress(modalityEntities)
        }

        val now = System.currentTimeMillis()
        restoreMonthlyHistory(uid)
        val workoutsRestored = restoreRecentWorkouts(uid)
        val socialRestored = restoreFriendsAndGroups(uid, now)

        if (workoutsRestored) {
            preferencesDataStore.setLastWorkoutSyncMillis(now)
        }
        if (socialRestored) {
            preferencesDataStore.setLastSocialSyncMillis(now)
        }

        val domainProfile = profileEntity.toDomain(modalityEntities)
        return if (domainProfile.isOnboardingCompleted) {
            val hasInterrupted = workoutDao.getActiveOrInterruptedWorkout(uid) != null
            AuthSessionResult.AuthenticatedComplete(
                userProfile = domainProfile,
                hasInterruptedWorkout = hasInterrupted
            )
        } else {
            AuthSessionResult.NeedsOnboarding(domainProfile)
        }
    }

    private suspend fun restoreMonthlyHistory(uid: String) {
        try {
            val historySnapshots = firestore.collection(USERS_COLLECTION)
                .document(uid)
                .collection(MONTHLY_HISTORY_SUBCOLLECTION)
                .get()
                .await()

            val historyEntities = historySnapshots.documents.mapNotNull { doc ->
                doc.toObject(UserMonthlyHistoryDto::class.java)
                    ?.toEntity(uid = uid, fallbackMonthKey = doc.id)
            }
            if (historyEntities.isNotEmpty()) {
                userDao.upsertMonthlyHistoryList(historyEntities)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Non-blocking: monthly history can refresh later without blocking sign-in.
        }
    }

    private suspend fun restoreRecentWorkouts(uid: String): Boolean {
        return try {
            val workoutsSnapshot = firestore.collection(WORKOUTS_COLLECTION)
                .whereEqualTo("uid", uid)
                .orderBy("startedAt", Query.Direction.DESCENDING)
                .limit(RESTORE_WORKOUTS_LIMIT)
                .get()
                .await()

            val workoutEntities = workoutsSnapshot.documents.mapNotNull { doc ->
                doc.toObject(WorkoutDto::class.java)
                    ?.toEntity(fallbackId = doc.id, fallbackUid = uid)
            }
            if (workoutEntities.isNotEmpty()) {
                workoutDao.upsertWorkouts(workoutEntities)
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Non-blocking: workouts restore is best-effort during sign-in.
            false
        }
    }

    private suspend fun restoreFriendsAndGroups(uid: String, cachedAt: Long): Boolean {
        var anySucceeded = false

        // 1. Amigos: consulta em lotes de 30 devido ao limite de 30 itens do operador `whereIn` no Firestore.
        try {
            val friendLinksSnapshot = firestore.collection(USERS_COLLECTION)
                .document(uid)
                .collection(FRIENDS_SUBCOLLECTION)
                .get()
                .await()

            val friendUids = friendLinksSnapshot.documents
                .map { doc -> doc.getString("friendUid")?.takeIf { it.isNotBlank() } ?: doc.id }
                .distinct()

            val friendEntities = if (friendUids.isEmpty()) {
                emptyList()
            } else {
                friendUids.chunked(FIRESTORE_WHERE_IN_LIMIT).flatMap { chunk ->
                    val profilesSnapshot = firestore.collection(USERS_COLLECTION)
                        .whereIn(FieldPath.documentId(), chunk)
                        .get()
                        .await()

                    profilesSnapshot.documents.mapNotNull { doc ->
                        doc.toObject(UserProfileDto::class.java)
                            ?.toCachedFriendEntity(fallbackUid = doc.id, cachedAt = cachedAt)
                    }
                }
            }

            socialCacheDao.replaceFriends(friendEntities)
            anySucceeded = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Non-blocking: social cache can refresh later.
        }

        // 2. Groups where the user is a member
        try {
            val groupsSnapshot = firestore.collection(GROUPS_COLLECTION)
                .whereArrayContains("memberUids", uid)
                .get()
                .await()

            val groupEntities = groupsSnapshot.documents.mapNotNull { doc ->
                doc.toObject(GroupDto::class.java)?.toCachedGroupEntity(
                    fallbackGroupId = doc.id,
                    isMember = true,
                    currentUserRank = null,
                    cachedAt = cachedAt
                )
            }

            socialCacheDao.replaceMyGroups(groupEntities)
            anySucceeded = true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Non-blocking: groups cache can refresh later.
        }

        return anySucceeded
    }

    private suspend fun createInitialLocalSession(firebaseUser: FirebaseUser): UserProfile {
        val now = System.currentTimeMillis()
        val monthKey = DateTimeKeys.currentMonthKey()
        val profileEntity = UserProfileEntity(
            uid = firebaseUser.uid,
            displayName = firebaseUser.displayName?.takeIf { it.isNotBlank() }
                ?: "Atleta MoviClub",
            username = "",
            photoUrl = firebaseUser.photoUrl?.toString(),
            profileScore = 0,
            currentStreak = 0,
            bestStreak = 0,
            lastWorkoutDate = null,
            weeklyGoalType = WeeklyGoalType.WORKOUTS_COUNT.name,
            weeklyGoalTarget = GameRules.DEFAULT_WEEKLY_WORKOUTS_TARGET,
            lastWeeklyBonusWeekKey = null,
            currentMonthKey = monthKey,
            currentMonthPoints = 0,
            currentLeague = League.BRONZE.name,
            totalWorkouts = 0,
            totalPoints = 0L,
            totalActiveMinutes = 0L,
            isPublicRanking = true,
            createdAt = now,
            updatedAt = now
        )
        val modalityEntities = defaultModalityEntities(firebaseUser.uid)

        database.withTransaction {
            userDao.upsertProfile(profileEntity)
            userDao.upsertModalityProgress(modalityEntities)
        }

        return profileEntity.toDomain(modalityEntities)
    }

    private fun normalizeUsername(raw: String): String =
        raw.trim().removePrefix("@").lowercase()

    /** Traduz códigos técnicos do Firestore e falhas de rede em mensagens amigáveis em pt-BR. */
    private fun mapFirestoreErrorToPortuguese(error: FirebaseFirestoreException): String {
        val offlineByMessage = error.message?.contains("offline", ignoreCase = true) == true
        return when {
            error.code == FirebaseFirestoreException.Code.UNAVAILABLE || offlineByMessage ->
                "Sem conexão com a internet para acessar seus dados no servidor. Verifique sua rede e tente novamente."
            error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Permissão negada ao acessar os dados do perfil no servidor."
            error.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                "Tempo esgotado ao conectar com o servidor. Tente novamente."
            else ->
                "Não foi possível acessar seus dados no servidor. Tente novamente."
        }
    }

    private companion object {
        const val USERNAMES_COLLECTION = "usernames"
        const val USERS_COLLECTION = "users"
        const val MONTHLY_HISTORY_SUBCOLLECTION = "monthly_history"
        const val FRIENDS_SUBCOLLECTION = "friends"
        const val WORKOUTS_COLLECTION = "workouts"
        const val GROUPS_COLLECTION = "groups"
        const val RESTORE_WORKOUTS_LIMIT = 50L
        const val FIRESTORE_WHERE_IN_LIMIT = 30
    }
}
