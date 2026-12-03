package com.moviclub.app.core.data.repository

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.moviclub.app.core.data.local.MoviClubDatabase
import com.moviclub.app.core.data.local.dao.UserDao
import com.moviclub.app.core.data.local.entity.UserProfileEntity
import com.moviclub.app.core.data.local.prefs.UserPreferencesDataStore
import com.moviclub.app.core.data.mapper.defaultModalityEntities
import com.moviclub.app.core.data.mapper.toDomain
import com.moviclub.app.core.data.mapper.toEntity
import com.moviclub.app.core.data.mapper.toModalityEntities
import com.moviclub.app.core.data.remote.GoogleAuthClient
import com.moviclub.app.core.data.remote.dto.UserMonthlyHistoryDto
import com.moviclub.app.core.data.remote.dto.UserProfileDto
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.AuthSessionResult
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.UserProfile
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.util.DateTimeKeys
import com.moviclub.app.core.util.DispatcherProvider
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

interface AuthRepository {
    val currentUserUid: String?
    fun observeCurrentUserProfile(): Flow<UserProfile?>
    suspend fun resolveSession(): AuthSessionResult
    suspend fun signInWithGoogleIdToken(
        idToken: String,
        onRestoringExistingAccount: () -> Unit = {}
    ): Result<AuthSessionResult>
    suspend fun signOut()
}

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val googleAuthClient: GoogleAuthClient,
    private val database: MoviClubDatabase,
    private val userDao: UserDao,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val networkMonitor: NetworkMonitor,
    private val dispatchers: DispatcherProvider
) : AuthRepository {

    override val currentUserUid: String?
        get() = firebaseAuth.currentUser?.uid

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

    override suspend fun resolveSession(): AuthSessionResult = withContext(dispatchers.io) {
        val firebaseUser = firebaseAuth.currentUser
        if (firebaseUser == null) {
            preferencesDataStore.setActiveUid(null)
            return@withContext AuthSessionResult.Unauthenticated
        }

        val uid = firebaseUser.uid
        preferencesDataStore.setActiveUid(uid)

        val localProfile = userDao.getProfile(uid)
        if (localProfile != null) {
            val localModalities = userDao.getModalityProgress(uid)
            val domainProfile = localProfile.toDomain(localModalities)
            if (domainProfile.isOnboardingCompleted) {
                return@withContext AuthSessionResult.AuthenticatedComplete(domainProfile)
            }

            if (networkMonitor.isCurrentlyOnline()) {
                val synced = trySyncRemoteProfileToLocal(firebaseUser)
                if (synced != null) return@withContext synced
            }
            return@withContext AuthSessionResult.NeedsOnboarding(domainProfile)
        }

        if (!networkMonitor.isCurrentlyOnline()) {
            return@withContext AuthSessionResult.OfflineProfileMissing
        }

        val synced = trySyncRemoteProfileToLocal(firebaseUser)
        if (synced != null) {
            return@withContext synced
        }

        val createdLocal = createInitialLocalSession(firebaseUser)
        AuthSessionResult.NeedsOnboarding(createdLocal)
    }

    override suspend fun signInWithGoogleIdToken(
        idToken: String,
        onRestoringExistingAccount: () -> Unit
    ): Result<AuthSessionResult> = withContext(dispatchers.io) {
        if (!networkMonitor.isCurrentlyOnline()) {
            return@withContext Result.failure(
                IllegalStateException("Sem conexão com a internet para login inicial.")
            )
        }

        try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = firebaseAuth.signInWithCredential(credential).await()
            val firebaseUser = authResult.user
                ?: return@withContext Result.failure(
                    IllegalStateException("Não foi possível obter os dados da conta Google.")
                )

            val previousActiveUid = preferencesDataStore.getActiveUid()
            if (previousActiveUid != null && previousActiveUid != firebaseUser.uid) {
                database.clearAllTables()
            }
            preferencesDataStore.setActiveUid(firebaseUser.uid)

            val remoteDoc = firestore.collection(USERS_COLLECTION)
                .document(firebaseUser.uid)
                .get()
                .await()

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
            throw e
        } catch (_: FirebaseNetworkException) {
            Result.failure(
                IllegalStateException("Sem conexão com a internet para login inicial.")
            )
        } catch (e: FirebaseFirestoreException) {
            Result.failure(IllegalStateException(mapFirestoreErrorToPortuguese(e)))
        } catch (_: FirebaseAuthException) {
            Result.failure(
                IllegalStateException("Falha na autenticação com o Google. Tente novamente.")
            )
        } catch (e: Exception) {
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

    override suspend fun signOut() = withContext(dispatchers.io) {
        googleAuthClient.clearCredentialState()
        firebaseAuth.signOut()
        database.clearAllTables()
        preferencesDataStore.clearSessionData()
    }

    private suspend fun trySyncRemoteProfileToLocal(
        firebaseUser: FirebaseUser
    ): AuthSessionResult? {
        return try {
            val snapshot = firestore.collection(USERS_COLLECTION)
                .document(firebaseUser.uid)
                .get()
                .await()

            if (!snapshot.exists()) {
                null
            } else {
                val dto = snapshot.toObject(UserProfileDto::class.java) ?: return null
                persistRemoteUserToRoom(firebaseUser.uid, dto)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun persistRemoteUserToRoom(
        uid: String,
        dto: UserProfileDto
    ): AuthSessionResult {
        val profileEntity = dto.toEntity(fallbackUid = uid)
        val modalityEntities = dto.toModalityEntities(fallbackUid = uid)

        userDao.upsertProfile(profileEntity)
        userDao.upsertModalityProgress(modalityEntities)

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

        val domainProfile = profileEntity.toDomain(modalityEntities)
        return if (domainProfile.isOnboardingCompleted) {
            AuthSessionResult.AuthenticatedComplete(domainProfile)
        } else {
            AuthSessionResult.NeedsOnboarding(domainProfile)
        }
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

        userDao.upsertProfile(profileEntity)
        userDao.upsertModalityProgress(modalityEntities)

        return profileEntity.toDomain(modalityEntities)
    }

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
                "Não foi possível carregar seu perfil no servidor. Tente novamente."
        }
    }

    private companion object {
        const val USERS_COLLECTION = "users"
        const val MONTHLY_HISTORY_SUBCOLLECTION = "monthly_history"
    }
}
