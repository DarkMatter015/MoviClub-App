package com.moviclub.app.core.data.repository

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.moviclub.app.core.data.local.dao.UserDao
import com.moviclub.app.core.data.local.dao.WorkoutDao
import com.moviclub.app.core.data.local.prefs.UserPreferencesDataStore
import com.moviclub.app.core.data.mapper.toDomain
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.calculator.ProfileScoreCalculator
import com.moviclub.app.core.domain.model.SensorSensitivity
import com.moviclub.app.core.domain.model.UserPreferences
import com.moviclub.app.core.domain.model.UserProfile
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.util.DateTimeKeys
import com.moviclub.app.core.util.DispatcherProvider
import java.time.LocalDate
import java.time.ZoneId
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

/**
 * Contrato de leitura/edição do perfil do usuário autenticado e das preferências locais.
 */
interface UserRepository {
    fun observeCurrentUserProfile(): Flow<UserProfile?>
    fun observeUserPreferences(): Flow<UserPreferences>
    suspend fun updateDisplayName(displayName: String): Result<UserProfile>
    suspend fun updateWeeklyGoal(
        goalType: WeeklyGoalType,
        target: Int
    ): Result<UserProfile>
    suspend fun updateGlobalRankingVisibility(isPublic: Boolean): Result<Boolean>
    suspend fun recalculateProfileScore(): Result<Int>
    suspend fun setSensorSensitivity(sensitivity: SensorSensitivity)
    suspend fun setKeepScreenOn(enabled: Boolean)
    suspend fun setWorkoutFeedbackHaptics(enabled: Boolean)
    suspend fun setNotifyStreakReminder(enabled: Boolean)
    suspend fun setStreakReminderTime(hour: Int, minute: Int)
    suspend fun setNotifyRankingAlerts(enabled: Boolean)
}

/**
 * Implementação de [UserRepository] combinando Room ([UserDao], [WorkoutDao]), DataStore
 * ([UserPreferencesDataStore]) e sincronização direta de metadados no Firestore (`users/{uid}`
 * e `monthly_rankings/{monthKey}/entries/{uid}`).
 */
@Singleton
class UserRepositoryImpl @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val userDao: UserDao,
    private val workoutDao: WorkoutDao,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val networkMonitor: NetworkMonitor,
    private val dispatchers: DispatcherProvider
) : UserRepository {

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

    override fun observeUserPreferences(): Flow<UserPreferences> =
        preferencesDataStore.userPreferences

    /**
     * Atualiza o `displayName` mantendo `@username` imutável.
     *
     * Quando online, executa transação no Firestore para atualizar `users/{uid}` e, caso já
     * exista entrada no ranking do mês vigente, propaga o nome para `monthly_rankings` antes
     * de persistir no Room.
     */
    override suspend fun updateDisplayName(displayName: String): Result<UserProfile> =
        withContext(dispatchers.io) {
            val uid = resolveActiveUid()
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

            val existingLocal = userDao.getProfile(uid)
                ?: return@withContext Result.failure(
                    IllegalStateException("Perfil local não encontrado. Tente sincronizar novamente.")
                )

            val immutableUsername = existingLocal.username.trim().lowercase()
            val now = System.currentTimeMillis()
            val nowTimestamp = Timestamp(Date(now))
            val currentMonthKey = DateTimeKeys.currentMonthKey()

            if (networkMonitor.isCurrentlyOnline()) {
                val userRef = firestore.collection(USERS_COLLECTION).document(uid)
                val rankingRef = firestore.collection(MONTHLY_RANKINGS_COLLECTION)
                    .document(currentMonthKey)
                    .collection(ENTRIES_SUBCOLLECTION)
                    .document(uid)

                try {
                    firestore.runTransaction { transaction ->
                        val rankingSnap = transaction.get(rankingRef)
                        transaction.set(
                            userRef,
                            mapOf(
                                "displayName" to cleanedDisplayName,
                                "updatedAt" to nowTimestamp
                            ),
                            SetOptions.merge()
                        )
                        if (rankingSnap.exists()) {
                            transaction.set(
                                rankingRef,
                                mapOf(
                                    "displayName" to cleanedDisplayName,
                                    "updatedAt" to nowTimestamp
                                ),
                                SetOptions.merge()
                            )
                        }
                    }.await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: FirebaseFirestoreException) {
                    return@withContext Result.failure(
                        IllegalStateException(mapFirestoreErrorToPortuguese(e))
                    )
                } catch (_: Exception) {
                    return@withContext Result.failure(
                        IllegalStateException("Não foi possível atualizar seu perfil agora. Tente novamente.")
                    )
                }
            }

            userDao.updateIdentity(
                uid = uid,
                displayName = cleanedDisplayName,
                username = immutableUsername,
                updatedAt = now
            )

            val updatedEntity = userDao.getProfile(uid)
                ?: existingLocal.copy(
                    displayName = cleanedDisplayName,
                    username = immutableUsername,
                    updatedAt = now
                )
            val modalities = userDao.getModalityProgress(uid)
            Result.success(updatedEntity.toDomain(modalities))
        }

    /**
     * Atualiza a meta semanal seguindo estratégia offline-first: grava primeiro no Room para efeito
     * imediato na UI e envia ao Firestore em modo best-effort com `SetOptions.merge()` se houver rede.
     */
    override suspend fun updateWeeklyGoal(
        goalType: WeeklyGoalType,
        target: Int
    ): Result<UserProfile> = withContext(dispatchers.io) {
        val uid = resolveActiveUid()
            ?: return@withContext Result.failure(
                IllegalStateException("Sessão expirada. Faça login novamente com sua conta Google.")
            )

        if (target <= 0) {
            return@withContext Result.failure(
                IllegalStateException("Escolha uma meta semanal válida.")
            )
        }

        val existingLocal = userDao.getProfile(uid)
            ?: return@withContext Result.failure(
                IllegalStateException("Perfil local não encontrado.")
            )

        val now = System.currentTimeMillis()
        userDao.updateWeeklyGoal(
            uid = uid,
            goalType = goalType.name,
            target = target,
            updatedAt = now
        )

        if (networkMonitor.isCurrentlyOnline()) {
            try {
                firestore.collection(USERS_COLLECTION)
                    .document(uid)
                    .set(
                        mapOf(
                            "weeklyGoalType" to goalType.name,
                            "weeklyGoalTarget" to target,
                            "updatedAt" to Timestamp(Date(now))
                        ),
                        SetOptions.merge()
                    )
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Offline-first: local weekly goal is already persisted and will remain active.
            }
        }

        val updatedEntity = userDao.getProfile(uid)
            ?: existingLocal.copy(
                weeklyGoalType = goalType.name,
                weeklyGoalTarget = target,
                updatedAt = now
            )
        val modalities = userDao.getModalityProgress(uid)
        Result.success(updatedEntity.toDomain(modalities))
    }

    /**
     * Altera a visibilidade no Ranking Global exigindo conectividade para manter consistência com
     * as queries públicas.
     *
     * A transação atualiza `isPublicOnGlobalRanking` em `users/{uid}` e `isPublic` na entrada
     * de `monthly_rankings/{monthKey}/entries/{uid}` (quando existente) antes de atualizar o Room.
     */
    override suspend fun updateGlobalRankingVisibility(isPublic: Boolean): Result<Boolean> =
        withContext(dispatchers.io) {
            val uid = resolveActiveUid()
                ?: return@withContext Result.failure(
                    IllegalStateException("Sessão expirada. Faça login novamente com sua conta Google.")
                )

            if (!networkMonitor.isCurrentlyOnline()) {
                return@withContext Result.failure(
                    IllegalStateException(
                        "Conecte-se à internet para atualizar sua visibilidade no Ranking Global."
                    )
                )
            }

            val now = System.currentTimeMillis()
            val nowTimestamp = Timestamp(Date(now))
            val currentMonthKey = DateTimeKeys.currentMonthKey()
            val userRef = firestore.collection(USERS_COLLECTION).document(uid)
            val rankingRef = firestore.collection(MONTHLY_RANKINGS_COLLECTION)
                .document(currentMonthKey)
                .collection(ENTRIES_SUBCOLLECTION)
                .document(uid)

            try {
                firestore.runTransaction { transaction ->
                    val rankingSnap = transaction.get(rankingRef)
                    transaction.set(
                        userRef,
                        mapOf(
                            "isPublicOnGlobalRanking" to isPublic,
                            "updatedAt" to nowTimestamp
                        ),
                        SetOptions.merge()
                    )
                    if (rankingSnap.exists()) {
                        transaction.set(
                            rankingRef,
                            mapOf(
                                "isPublic" to isPublic,
                                "updatedAt" to nowTimestamp
                            ),
                            SetOptions.merge()
                        )
                    }
                }.await()

                userDao.updateGlobalRankingVisibility(
                    uid = uid,
                    isPublic = isPublic,
                    updatedAt = now
                )
                Result.success(isPublic)
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseFirestoreException) {
                Result.failure(IllegalStateException(mapFirestoreErrorToPortuguese(e)))
            } catch (_: Exception) {
                Result.failure(
                    IllegalStateException(
                        "Não foi possível atualizar sua visibilidade no Ranking Global. Tente novamente."
                    )
                )
            }
        }

    /** Recalcula o `profileScore` localmente usando a janela deslizante de treinos concluídos no Room. */
    override suspend fun recalculateProfileScore(): Result<Int> = withContext(dispatchers.io) {
        val uid = resolveActiveUid()
            ?: return@withContext Result.failure(
                IllegalStateException("Usuário não autenticado.")
            )

        val zoneId = ZoneId.systemDefault()
        val today = LocalDate.now(zoneId)
        val windowStartMillis = today
            .minusDays(GameRules.PROFILE_SCORE_WINDOW_DAYS - 1L)
            .atStartOfDay(zoneId)
            .toInstant()
            .toEpochMilli()

        val recentWorkouts = workoutDao
            .getCompletedWorkoutsSince(uid = uid, fromEpochMillis = windowStartMillis)
            .map { it.toDomain() }

        val computedScore = ProfileScoreCalculator.calculate(
            workouts = recentWorkouts,
            today = today,
            zoneId = zoneId
        )

        userDao.updateProfileScore(
            uid = uid,
            profileScore = computedScore,
            updatedAt = System.currentTimeMillis()
        )
        Result.success(computedScore)
    }

    override suspend fun setSensorSensitivity(sensitivity: SensorSensitivity) =
        withContext(dispatchers.io) {
            preferencesDataStore.setSensorSensitivity(sensitivity.name)
        }

    override suspend fun setKeepScreenOn(enabled: Boolean) = withContext(dispatchers.io) {
        preferencesDataStore.setKeepScreenOn(enabled)
    }

    override suspend fun setWorkoutFeedbackHaptics(enabled: Boolean) =
        withContext(dispatchers.io) {
            preferencesDataStore.setWorkoutFeedbackHaptics(enabled)
        }

    override suspend fun setNotifyStreakReminder(enabled: Boolean) =
        withContext(dispatchers.io) {
            preferencesDataStore.setNotifyStreakReminder(enabled)
        }

    override suspend fun setStreakReminderTime(hour: Int, minute: Int) =
        withContext(dispatchers.io) {
            preferencesDataStore.setStreakReminderTime(hour, minute)
        }

    override suspend fun setNotifyRankingAlerts(enabled: Boolean) =
        withContext(dispatchers.io) {
            preferencesDataStore.setNotifyRankingAlerts(enabled)
        }

    private suspend fun resolveActiveUid(): String? =
        firebaseAuth.currentUser?.uid ?: preferencesDataStore.getActiveUid()

    private fun mapFirestoreErrorToPortuguese(error: FirebaseFirestoreException): String {
        val offlineByMessage = error.message?.contains("offline", ignoreCase = true) == true
        return when {
            error.code == FirebaseFirestoreException.Code.UNAVAILABLE || offlineByMessage ->
                "Sem conexão com a internet para atualizar seus dados. Verifique sua rede e tente novamente."
            error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Permissão negada ao atualizar os dados do perfil no servidor."
            error.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                "Tempo esgotado ao conectar com o servidor. Tente novamente."
            else ->
                "Não foi possível atualizar seus dados no servidor. Tente novamente."
        }
    }

    private companion object {
        const val USERS_COLLECTION = "users"
        const val MONTHLY_RANKINGS_COLLECTION = "monthly_rankings"
        const val ENTRIES_SUBCOLLECTION = "entries"
    }
}
