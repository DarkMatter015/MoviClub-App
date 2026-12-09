package com.moviclub.app.core.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.moviclub.app.core.data.local.dao.SocialCacheDao
import com.moviclub.app.core.data.local.dao.UserDao
import com.moviclub.app.core.data.local.dao.WorkoutDao
import com.moviclub.app.core.data.local.entity.WorkoutEntity
import com.moviclub.app.core.data.local.prefs.UserPreferencesDataStore
import com.moviclub.app.core.data.mapper.toDomain
import com.moviclub.app.core.data.mapper.toDto
import com.moviclub.app.core.data.remote.dto.ModalityStatsDto
import com.moviclub.app.core.data.remote.dto.RankingEntryDto
import com.moviclub.app.core.data.remote.dto.UserMonthlyHistoryDto
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.SyncStatus
import com.moviclub.app.core.util.DateTimeKeys
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.Date
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

@HiltWorker
class SyncWorkoutWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val userDao: UserDao,
    private val workoutDao: WorkoutDao,
    private val socialCacheDao: SocialCacheDao,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val networkMonitor: NetworkMonitor
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val currentUid = firebaseAuth.currentUser?.uid ?: return Result.success()

        if (inputData.getBoolean(KEY_RETRY_FAILED, false)) {
            workoutDao.resetFailedWorkoutsToPending()
        }

        if (!networkMonitor.isCurrentlyOnline()) {
            return Result.retry()
        }

        val pendingWorkouts = workoutDao.getPendingSyncWorkouts()
            .filter { it.uid == currentUid }

        if (pendingWorkouts.isEmpty()) {
            return Result.success()
        }

        var shouldRetry = false

        for (entity in pendingWorkouts) {
            val outcome = syncSingleWorkout(entity = entity, uid = currentUid)
            if (outcome == SingleSyncOutcome.RETRY) {
                shouldRetry = true
            }
        }

        return if (shouldRetry) Result.retry() else Result.success()
    }

    private suspend fun syncSingleWorkout(
        entity: WorkoutEntity,
        uid: String
    ): SingleSyncOutcome {
        val nextAttempt = entity.syncAttempts + 1
        workoutDao.updateSyncStatus(
            id = entity.id,
            status = SyncStatus.SYNCING.name,
            attempts = nextAttempt,
            error = null,
            syncedAt = null
        )

        val workout = entity.toDomain()
        val monthKey = workout.monthKey.ifBlank {
            DateTimeKeys.monthKeyFromEpochMillis(workout.startedAt)
        }
        val deltaPoints = workout.totalAwardedPoints.coerceAtLeast(0)
        val activeMinutes = (workout.activeDurationSec / 60L).coerceAtLeast(0L)

        val localProfile = userDao.getProfile(uid)
        val localModalities = userDao.getModalityProgress(uid)
        val displayName = localProfile?.displayName?.ifBlank { "Atleta MoviClub" } ?: "Atleta MoviClub"
        val username = localProfile?.username.orEmpty()
        val photoUrl = localProfile?.photoUrl
        val isPublicRanking = localProfile?.isPublicRanking ?: true
        val nowMillis = System.currentTimeMillis()
        val nowTimestamp = Timestamp(Date(nowMillis))

        val workoutRef = firestore.collection(WORKOUTS_COLLECTION).document(workout.id)
        val userRef = firestore.collection(USERS_COLLECTION).document(uid)
        val rankingRef = firestore.collection(MONTHLY_RANKINGS_COLLECTION)
            .document(monthKey)
            .collection(ENTRIES_SUBCOLLECTION)
            .document(uid)
        val historyRef = userRef.collection(MONTHLY_HISTORY_SUBCOLLECTION).document(monthKey)

        return try {
            // Stage 1: Atomic & idempotent main Firestore transaction
            val alreadyExistedRemotely = firestore.runTransaction { transaction ->
                val existingWorkoutSnap = transaction.get(workoutRef)
                if (existingWorkoutSnap.exists()) {
                    return@runTransaction true
                }

                val rankingSnap = transaction.get(rankingRef)
                val historySnap = transaction.get(historyRef)

                val prevRankingPoints = rankingSnap.getLong("points")?.toInt()?.coerceAtLeast(0) ?: 0
                val prevRankingWorkouts = rankingSnap.getLong("workoutsCount")?.toInt()?.coerceAtLeast(0) ?: 0
                val newRankingPoints = prevRankingPoints + deltaPoints
                val newRankingWorkouts = prevRankingWorkouts + 1
                val newRankingLeague = League.fromPoints(newRankingPoints).name

                val prevHistoryPoints = historySnap.getLong("points")?.toInt()?.coerceAtLeast(0) ?: 0
                val prevHistoryWorkouts = historySnap.getLong("workoutsCount")?.toInt()?.coerceAtLeast(0) ?: 0
                val prevHistoryMinutes = historySnap.getLong("activeMinutes")?.coerceAtLeast(0L) ?: 0L
                val newHistoryPoints = prevHistoryPoints + deltaPoints
                val newHistoryWorkouts = prevHistoryWorkouts + 1
                val newHistoryMinutes = prevHistoryMinutes + activeMinutes
                val newHistoryLeague = League.fromPoints(newHistoryPoints).name

                transaction.set(workoutRef, workout.toDto(userDisplayName = displayName))

                transaction.set(
                    rankingRef,
                    RankingEntryDto(
                        uid = uid,
                        displayName = displayName,
                        username = username,
                        photoUrl = photoUrl,
                        points = newRankingPoints,
                        workoutsCount = newRankingWorkouts,
                        league = newRankingLeague,
                        isPublic = isPublicRanking,
                        updatedAt = nowTimestamp
                    ),
                    SetOptions.merge()
                )

                transaction.set(
                    historyRef,
                    UserMonthlyHistoryDto(
                        monthKey = monthKey,
                        points = newHistoryPoints,
                        workoutsCount = newHistoryWorkouts,
                        finalLeague = newHistoryLeague,
                        activeMinutes = newHistoryMinutes,
                        updatedAt = nowTimestamp
                    ),
                    SetOptions.merge()
                )

                if (localProfile != null) {
                    val modalityStatsMap = localModalities.associate { mod ->
                        mod.modality to ModalityStatsDto(
                            xp = mod.xp,
                            level = mod.level,
                            workoutsCount = mod.workoutsCount,
                            totalMinutes = mod.totalMinutes,
                            totalDistanceMeters = mod.totalDistanceMeters
                        )
                    }
                    val currentMonthKey = DateTimeKeys.currentMonthKey()
                    val userUpdates = mutableMapOf<String, Any?>(
                        "currentStreak" to localProfile.currentStreak,
                        "bestStreak" to localProfile.bestStreak,
                        "lastWorkoutDate" to localProfile.lastWorkoutDate,
                        "lastWeeklyBonusWeekKey" to localProfile.lastWeeklyBonusWeekKey,
                        "profileScore" to localProfile.profileScore,
                        "modalityStats" to modalityStatsMap,
                        "totalWorkouts" to localProfile.totalWorkouts,
                        "totalPoints" to localProfile.totalPoints,
                        "totalActiveMinutes" to localProfile.totalActiveMinutes,
                        "updatedAt" to nowTimestamp
                    )
                    if (monthKey == currentMonthKey) {
                        userUpdates["currentMonthKey"] = currentMonthKey
                        userUpdates["currentMonthPoints"] = newRankingPoints
                        userUpdates["currentLeague"] = newRankingLeague
                    }
                    transaction.set(userRef, userUpdates, SetOptions.merge())
                }

                false
            }.await()

            // Stage 2: Resilient best-effort group ranking updates
            if (!alreadyExistedRemotely) {
                syncGroupRankingsBestEffort(
                    uid = uid,
                    monthKey = monthKey,
                    deltaPoints = deltaPoints,
                    displayName = displayName,
                    username = username,
                    photoUrl = photoUrl,
                    isPublic = isPublicRanking,
                    nowTimestamp = nowTimestamp
                )
            }

            // Stage 3: Confirm locally in Room + DataStore
            val confirmedMillis = System.currentTimeMillis()
            workoutDao.updateSyncStatus(
                id = entity.id,
                status = SyncStatus.SYNCED.name,
                attempts = nextAttempt,
                error = null,
                syncedAt = confirmedMillis
            )
            preferencesDataStore.setLastWorkoutSyncMillis(confirmedMillis)
            SingleSyncOutcome.SUCCESS
        } catch (e: CancellationException) {
            workoutDao.updateSyncStatus(
                id = entity.id,
                status = SyncStatus.PENDING.name,
                attempts = entity.syncAttempts,
                error = entity.lastSyncError,
                syncedAt = null
            )
            throw e
        } catch (e: Exception) {
            handleSyncError(
                entity = entity,
                attempt = nextAttempt,
                error = e
            )
        }
    }

    private suspend fun syncGroupRankingsBestEffort(
        uid: String,
        monthKey: String,
        deltaPoints: Int,
        displayName: String,
        username: String,
        photoUrl: String?,
        isPublic: Boolean,
        nowTimestamp: Timestamp
    ) {
        val myGroupIds = socialCacheDao.getMyGroupIds()
        for (groupId in myGroupIds) {
            val groupRankingRef = firestore.collection(GROUPS_COLLECTION)
                .document(groupId)
                .collection(RANKINGS_SUBCOLLECTION)
                .document(monthKey)
                .collection(ENTRIES_SUBCOLLECTION)
                .document(uid)

            try {
                firestore.runTransaction { transaction ->
                    val snap = transaction.get(groupRankingRef)
                    val prevPoints = snap.getLong("points")?.toInt()?.coerceAtLeast(0) ?: 0
                    val prevWorkouts = snap.getLong("workoutsCount")?.toInt()?.coerceAtLeast(0) ?: 0
                    val nextPoints = prevPoints + deltaPoints
                    val nextWorkouts = prevWorkouts + 1

                    transaction.set(
                        groupRankingRef,
                        RankingEntryDto(
                            uid = uid,
                            displayName = displayName,
                            username = username,
                            photoUrl = photoUrl,
                            points = nextPoints,
                            workoutsCount = nextWorkouts,
                            league = League.fromPoints(nextPoints).name,
                            isPublic = isPublic,
                            updatedAt = nowTimestamp
                        ),
                        SetOptions.merge()
                    )
                }.await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                    e.code == FirebaseFirestoreException.Code.NOT_FOUND
                ) {
                    socialCacheDao.deleteGroupById(groupId)
                }
            } catch (_: Exception) {
                // Best-effort: isolated per-group failure must never block the main workout sync.
            }
        }
    }

    private suspend fun handleSyncError(
        entity: WorkoutEntity,
        attempt: Int,
        error: Exception
    ): SingleSyncOutcome {
        val isTransient = isTransientError(error) && attempt < MAX_RETRY_ATTEMPTS
        val friendlyMessage = mapErrorToPortuguese(error)

        return if (isTransient) {
            workoutDao.updateSyncStatus(
                id = entity.id,
                status = SyncStatus.PENDING.name,
                attempts = attempt,
                error = friendlyMessage,
                syncedAt = null
            )
            SingleSyncOutcome.RETRY
        } else {
            workoutDao.updateSyncStatus(
                id = entity.id,
                status = SyncStatus.FAILED.name,
                attempts = attempt,
                error = friendlyMessage,
                syncedAt = null
            )
            SingleSyncOutcome.FAILED
        }
    }

    private fun isTransientError(error: Exception): Boolean {
        if (!networkMonitor.isCurrentlyOnline()) return true
        if (error is FirebaseNetworkException) return true
        if (error is FirebaseFirestoreException) {
            return when (error.code) {
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
                FirebaseFirestoreException.Code.ABORTED,
                FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED,
                FirebaseFirestoreException.Code.INTERNAL -> true
                else -> false
            }
        }
        return error.message?.contains("offline", ignoreCase = true) == true
    }

    private fun mapErrorToPortuguese(error: Exception): String = when (error) {
        is FirebaseNetworkException -> "Sem conexão com a internet durante o envio."
        is FirebaseFirestoreException -> when (error.code) {
            FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Serviço temporariamente indisponível. Tente novamente em instantes."
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                "A conexão demorou mais que o esperado. Tente novamente."
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Não foi possível confirmar sua sessão. Tente entrar novamente na sua conta."
            FirebaseFirestoreException.Code.INVALID_ARGUMENT ->
                "Não foi possível validar os dados do treino para envio."
            else -> "Não foi possível sincronizar no momento. Tente novamente em instantes."
        }
        else -> "Não foi possível sincronizar no momento. Tente novamente em instantes."
    }

    private enum class SingleSyncOutcome {
        SUCCESS,
        RETRY,
        FAILED
    }

    companion object {
        const val KEY_RETRY_FAILED = "retry_failed"
        private const val MAX_RETRY_ATTEMPTS = 5
        private const val WORKOUTS_COLLECTION = "workouts"
        private const val USERS_COLLECTION = "users"
        private const val MONTHLY_RANKINGS_COLLECTION = "monthly_rankings"
        private const val MONTHLY_HISTORY_SUBCOLLECTION = "monthly_history"
        private const val GROUPS_COLLECTION = "groups"
        private const val RANKINGS_SUBCOLLECTION = "rankings"
        private const val ENTRIES_SUBCOLLECTION = "entries"
    }
}
