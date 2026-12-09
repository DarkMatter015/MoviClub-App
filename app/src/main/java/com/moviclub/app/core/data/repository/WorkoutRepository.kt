package com.moviclub.app.core.data.repository

import androidx.room.withTransaction
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.moviclub.app.core.data.local.MoviClubDatabase
import com.moviclub.app.core.data.local.dao.GymRoutineDao
import com.moviclub.app.core.data.local.dao.UserDao
import com.moviclub.app.core.data.local.dao.WorkoutDao
import com.moviclub.app.core.data.local.entity.ModalityProgressEntity
import com.moviclub.app.core.data.local.entity.MonthlyHistoryEntity
import com.moviclub.app.core.data.local.entity.UserProfileEntity
import com.moviclub.app.core.data.local.prefs.UserPreferencesDataStore
import com.moviclub.app.core.data.mapper.defaultModalityEntities
import com.moviclub.app.core.data.mapper.toDomain
import com.moviclub.app.core.data.mapper.toEntity
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.calculator.CaloriesCalculator
import com.moviclub.app.core.domain.calculator.GymRoutineUpdater
import com.moviclub.app.core.domain.calculator.LevelCalculator
import com.moviclub.app.core.domain.calculator.PointsCalculator
import com.moviclub.app.core.domain.calculator.ProfileScoreCalculator
import com.moviclub.app.core.domain.calculator.StreakCalculator
import com.moviclub.app.core.domain.calculator.UpdatedStreak
import com.moviclub.app.core.domain.model.CompletedGymExercise
import com.moviclub.app.core.domain.model.GymRoutine
import com.moviclub.app.core.domain.model.GymSetEntry
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.RoutineExerciseTemplate
import com.moviclub.app.core.domain.model.SyncStatus
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.domain.model.Workout
import com.moviclub.app.core.domain.model.WorkoutStatus
import com.moviclub.app.core.sync.SyncScheduler
import com.moviclub.app.core.util.DateTimeKeys
import com.moviclub.app.core.util.DispatcherProvider
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Contrato de persistência offline-first de treinos concluídos e rotinas de academia.
 */
interface WorkoutRepository {
    fun observeCompletedWorkouts(modality: Modality? = null): Flow<List<Workout>>
    fun observeWorkoutById(id: String): Flow<Workout?>
    suspend fun getWorkoutById(id: String): Workout?
    fun observeGymRoutines(): Flow<List<GymRoutine>>
    suspend fun getGymRoutineById(id: String): GymRoutine?
    suspend fun saveGymRoutine(
        name: String,
        notes: String,
        exercises: List<RoutineExerciseTemplate>,
        existingId: String? = null
    ): Result<GymRoutine>
    suspend fun deleteGymRoutine(id: String)
    suspend fun getPreviousSetsByExerciseId(): Map<String, List<GymSetEntry>>
    suspend fun finalizeCompletedWorkout(
        workoutId: String,
        modality: Modality,
        startedAt: Long,
        endedAt: Long,
        durationSeconds: Long,
        activeDurationSec: Long,
        distanceMeters: Double,
        steps: Int,
        averageIntensity: Double,
        maxIntensity: Float,
        intensitySamples: List<Float>,
        routePolyline: String?,
        gymExercises: List<CompletedGymExercise>,
        routineId: String?
    ): Result<Workout>
    suspend fun updateUnsyncedDescription(workoutId: String, description: String): Result<Unit>
    fun enqueueSync()
    suspend fun deleteUnsyncedWorkout(workoutId: String): Result<Unit>
}

/**
 * Implementação offline-first de [WorkoutRepository].
 *
 * Toda criação, edição de descrição e exclusão de treino ocorre primeiro em transações locais
 * do Room ([MoviClubDatabase]), mantendo a UI responsiva sem depender da nuvem. A sincronização
 * remota é delegada ao [SyncScheduler] ([WorkManagerSyncScheduler]), que executa [SyncWorkoutWorker].
 */
@Singleton
class WorkoutRepositoryImpl @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val database: MoviClubDatabase,
    private val userDao: UserDao,
    private val workoutDao: WorkoutDao,
    private val gymRoutineDao: GymRoutineDao,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val syncScheduler: SyncScheduler,
    private val dispatchers: DispatcherProvider
) : WorkoutRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeCompletedWorkouts(modality: Modality?): Flow<List<Workout>> =
        preferencesDataStore.activeUid.flatMapLatest { activeUid ->
            val resolvedUid = activeUid ?: firebaseAuth.currentUser?.uid
            if (resolvedUid.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                workoutDao.observeCompletedWorkouts(
                    uid = resolvedUid,
                    modality = modality?.name
                ).map { entities -> entities.map { it.toDomain() } }
            }
        }

    override fun observeWorkoutById(id: String): Flow<Workout?> =
        workoutDao.observeWorkoutById(id).map { it?.toDomain() }

    override suspend fun getWorkoutById(id: String): Workout? = withContext(dispatchers.io) {
        workoutDao.getWorkoutById(id)?.toDomain()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeGymRoutines(): Flow<List<GymRoutine>> =
        preferencesDataStore.activeUid.flatMapLatest { activeUid ->
            val resolvedUid = activeUid ?: firebaseAuth.currentUser?.uid
            if (resolvedUid.isNullOrBlank()) {
                flowOf(emptyList())
            } else {
                gymRoutineDao.observeRoutines(resolvedUid)
                    .map { entities -> entities.map { it.toDomain() } }
            }
        }

    override suspend fun getGymRoutineById(id: String): GymRoutine? = withContext(dispatchers.io) {
        gymRoutineDao.getRoutineById(id)?.toDomain()
    }

    override suspend fun saveGymRoutine(
        name: String,
        notes: String,
        exercises: List<RoutineExerciseTemplate>,
        existingId: String?
    ): Result<GymRoutine> = withContext(dispatchers.io) {
        val uid = resolveActiveUid()
            ?: return@withContext Result.failure(
                IllegalStateException("Sessão expirada. Faça login novamente.")
            )

        val cleanedName = name.trim()
        if (cleanedName.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("Informe um nome para a rotina de academia.")
            )
        }
        if (exercises.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("Adicione ao menos um exercício à rotina.")
            )
        }

        val existing = existingId?.let { gymRoutineDao.getRoutineById(it) }
        val routine = GymRoutine(
            id = existing?.id ?: existingId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString(),
            uid = uid,
            name = cleanedName,
            notes = notes.trim(),
            exercises = exercises,
            lastPerformedAt = existing?.lastPerformedAt,
            updatedAt = System.currentTimeMillis()
        )

        gymRoutineDao.upsertRoutine(routine.toEntity())
        Result.success(routine)
    }

    override suspend fun deleteGymRoutine(id: String) {
        withContext(dispatchers.io) {
            gymRoutineDao.deleteRoutine(id)
        }
    }

    /**
     * Varre o histórico local de musculação (ordenado do mais recente ao mais antigo) para pré-carregar
     * as últimas séries válidas (concluídas ou com carga editada) de cada `exerciseId`.
     */
    override suspend fun getPreviousSetsByExerciseId(): Map<String, List<GymSetEntry>> =
        withContext(dispatchers.io) {
            val uid = resolveActiveUid() ?: return@withContext emptyMap()
            val completedGymWorkouts = workoutDao
                .getCompletedWorkoutsSince(uid = uid, fromEpochMillis = 0L)
                .filter { it.modality == Modality.GYM.name }

            val previousSets = mutableMapOf<String, List<GymSetEntry>>()
            for (entity in completedGymWorkouts) {
                val domainWorkout = entity.toDomain()
                for (exercise in domainWorkout.gymExercises) {
                    if (previousSets.containsKey(exercise.exerciseId) || exercise.sets.isEmpty()) {
                        continue
                    }
                    val completedSets = exercise.sets.filter { it.isCompleted }
                    val hasEditedWeight = exercise.sets.any { it.weightKg > 0.0 }
                    val rememberedSets = when {
                        completedSets.isNotEmpty() -> completedSets
                        hasEditedWeight -> exercise.sets
                        else -> continue
                    }
                    previousSets[exercise.exerciseId] = rememberedSets
                }
            }
            previousSets
        }

    /**
     * Finaliza e persiste um treino localmente de forma atômica no Room (`database.withTransaction`).
     *
     * Fluxo dentro da transação:
     * 1. **Guarda de idempotência**: se `workoutId` já estiver `COMPLETED`, retorna-o sem duplicar pontos.
     * 2. Calcula pontos, calorias e bônus semanal (apenas 1 vez por `weekKey`).
     * 3. Grava o treino com `status = COMPLETED` e `syncStatus = PENDING`.
     * 4. Atualiza `user_profile` (streak, pontos do mês, liga, `profileScore` e totais),
     *    `modality_progress` (XP/nível da modalidade) e `monthly_history`.
     * 5. Limpa as tabelas temporárias de gravação (`recording_route_points`, `recording_intensity_samples`)
     *    e atualiza a rotina de academia vinculada (`routineId`), se houver.
     *
     * O envio ao Firestore ocorre de maneira assíncrona quando o chamador invoca [enqueueSync].
     */
    override suspend fun finalizeCompletedWorkout(
        workoutId: String,
        modality: Modality,
        startedAt: Long,
        endedAt: Long,
        durationSeconds: Long,
        activeDurationSec: Long,
        distanceMeters: Double,
        steps: Int,
        averageIntensity: Double,
        maxIntensity: Float,
        intensitySamples: List<Float>,
        routePolyline: String?,
        gymExercises: List<CompletedGymExercise>,
        routineId: String?
    ): Result<Workout> = withContext(dispatchers.io) {
        val uid = resolveActiveUid()
            ?: return@withContext Result.failure(
                IllegalStateException("Usuário não autenticado para salvar o treino.")
            )

        val safeStartedAt = startedAt.coerceAtLeast(1L)
        val safeEndedAt = endedAt.coerceAtLeast(safeStartedAt)
        val safeDurationSeconds = durationSeconds.coerceAtLeast(0L)
        val safeActiveDurationSec = activeDurationSec.coerceAtLeast(0L)
        val safeDistanceMeters = if (modality.usesLocation) distanceMeters.coerceAtLeast(0.0) else 0.0
        val safeSteps = steps.coerceAtLeast(0)
        val safeAvgIntensity = averageIntensity.coerceAtLeast(0.0)
        val safeMaxIntensity = maxIntensity.coerceAtLeast(0f)

        val completedSets = gymExercises.sumOf { it.completedSetsCount }
        val totalVolumeKg = gymExercises.sumOf { it.totalVolumeKg }

        val points = PointsCalculator.calculate(
            modality = modality,
            activeMinutes = safeActiveDurationSec / 60.0,
            distanceKilometers = safeDistanceMeters / 1000.0,
            averageIntensity = safeAvgIntensity,
            completedGymSets = completedSets,
            totalGymVolumeKg = totalVolumeKg
        )
        val caloriesKcal = CaloriesCalculator.estimate(
            modality = modality,
            activeDurationSec = safeActiveDurationSec,
            distanceMeters = safeDistanceMeters,
            completedGymSets = completedSets,
            totalGymVolumeKg = totalVolumeKg
        )

        val zoneId = ZoneId.systemDefault()
        val today = LocalDate.now(zoneId)
        val workoutDate = Instant.ofEpochMilli(safeStartedAt).atZone(zoneId).toLocalDate()
        val monthKey = DateTimeKeys.monthKeyFromEpochMillis(safeStartedAt, zoneId)
        val weekKey = DateTimeKeys.weekKeyFromEpochMillis(safeStartedAt, zoneId)
        val activeMonthKey = DateTimeKeys.currentMonthKey(zoneId)
        val now = System.currentTimeMillis()

        val existingMonthlyHistory = userDao.observeMonthlyHistory(uid)
            .first()
            .firstOrNull { it.monthKey == monthKey }

        val savedWorkout = database.withTransaction {
            val existingWorkout = workoutDao.getWorkoutById(workoutId)
            if (existingWorkout != null && existingWorkout.status == WorkoutStatus.COMPLETED.name) {
                return@withTransaction existingWorkout.toDomain()
            }

            val profile = userDao.getProfile(uid) ?: createFallbackProfile(uid, now, activeMonthKey)
            val allCompletedBefore = workoutDao.getCompletedWorkoutsSince(uid = uid, fromEpochMillis = 0L)
                .filter { it.id != workoutId }

            val weekWorkoutsBefore = allCompletedBefore.filter { it.weekKey == weekKey }
            val goalType = WeeklyGoalType.fromNameOrDefault(profile.weeklyGoalType)
            val goalTarget = profile.weeklyGoalTarget.coerceAtLeast(1)
            val goalReached = when (goalType) {
                WeeklyGoalType.WORKOUTS_COUNT -> (weekWorkoutsBefore.size + 1) >= goalTarget
                WeeklyGoalType.POINTS -> (weekWorkoutsBefore.sumOf { it.points } + points) >= goalTarget
            }
            val weeklyBonusAwarded = if (goalReached && profile.lastWeeklyBonusWeekKey != weekKey) {
                GameRules.WEEKLY_GOAL_BONUS_POINTS
            } else {
                0
            }
            val totalAwardedPoints = points + weeklyBonusAwarded

            val workout = Workout(
                id = workoutId,
                modality = modality,
                durationSeconds = safeDurationSeconds,
                distanceMeters = safeDistanceMeters,
                averageIntensity = safeAvgIntensity,
                startedAt = safeStartedAt,
                description = existingWorkout?.description?.takeIf { it.isNotBlank() },
                points = points,
                syncStatus = SyncStatus.PENDING,
                uid = uid,
                endedAt = safeEndedAt,
                activeDurationSec = safeActiveDurationSec,
                steps = safeSteps,
                maxIntensity = safeMaxIntensity,
                intensitySamples = intensitySamples,
                routePolyline = if (modality.usesLocation) routePolyline else null,
                modalityWeight = modality.multiplier,
                weeklyBonusAwarded = weeklyBonusAwarded,
                monthKey = monthKey,
                weekKey = weekKey,
                status = WorkoutStatus.COMPLETED,
                syncAttempts = 0,
                lastSyncError = null,
                syncedAt = null,
                caloriesKcal = caloriesKcal,
                gymExercises = gymExercises
            )

            workoutDao.upsertWorkout(workout.toEntity())

            val activeMinutesDelta = (safeActiveDurationSec / 60L).coerceAtLeast(0L)
            val updatedStreak = StreakCalculator.computeUpdatedStreak(
                currentStreak = profile.currentStreak,
                bestStreak = profile.bestStreak,
                lastWorkoutDate = profile.lastWorkoutDate,
                workoutDate = workoutDate
            )
            val baseCurrentMonthPoints = if (profile.currentMonthKey == activeMonthKey) {
                profile.currentMonthPoints.coerceAtLeast(0)
            } else {
                0
            }
            val nextCurrentMonthPoints = if (monthKey == activeMonthKey) {
                baseCurrentMonthPoints + totalAwardedPoints
            } else {
                baseCurrentMonthPoints
            }
            val nextCurrentLeague = League.fromPoints(nextCurrentMonthPoints).name

            val windowStartMillis = today
                .minusDays(GameRules.PROFILE_SCORE_WINDOW_DAYS - 1L)
                .atStartOfDay(zoneId)
                .toInstant()
                .toEpochMilli()
            val recentWorkouts = workoutDao
                .getCompletedWorkoutsSince(uid = uid, fromEpochMillis = windowStartMillis)
                .map { it.toDomain() }
            val nextProfileScore = ProfileScoreCalculator.calculate(
                workouts = recentWorkouts,
                today = today,
                zoneId = zoneId
            )

            userDao.upsertProfile(
                profile.copy(
                    profileScore = nextProfileScore,
                    currentStreak = updatedStreak.currentStreak,
                    bestStreak = updatedStreak.bestStreak,
                    lastWorkoutDate = updatedStreak.lastWorkoutDate,
                    lastWeeklyBonusWeekKey = if (weeklyBonusAwarded > 0) {
                        weekKey
                    } else {
                        profile.lastWeeklyBonusWeekKey
                    },
                    currentMonthKey = activeMonthKey,
                    currentMonthPoints = nextCurrentMonthPoints,
                    currentLeague = nextCurrentLeague,
                    totalWorkouts = (profile.totalWorkouts + 1).coerceAtLeast(1),
                    totalPoints = (profile.totalPoints + totalAwardedPoints).coerceAtLeast(0L),
                    totalActiveMinutes = (profile.totalActiveMinutes + activeMinutesDelta)
                        .coerceAtLeast(0L),
                    updatedAt = now
                )
            )

            val existingModalities = userDao.getModalityProgress(uid)
                .ifEmpty { defaultModalityEntities(uid) }
                .associateBy { it.modality }

            val updatedModalities = Modality.entries.map { entryModality ->
                val current = existingModalities[entryModality.name] ?: ModalityProgressEntity(
                    uid = uid,
                    modality = entryModality.name,
                    xp = 0L,
                    level = 0,
                    workoutsCount = 0,
                    totalMinutes = 0L,
                    totalDistanceMeters = 0.0
                )
                if (entryModality == modality) {
                    val nextXp = (current.xp + points).coerceAtLeast(0L)
                    val nextCount = (current.workoutsCount + 1).coerceAtLeast(1)
                    current.copy(
                        xp = nextXp,
                        level = LevelCalculator.levelFor(xp = nextXp, workoutsCount = nextCount),
                        workoutsCount = nextCount,
                        totalMinutes = (current.totalMinutes + activeMinutesDelta).coerceAtLeast(0L),
                        totalDistanceMeters = (current.totalDistanceMeters + safeDistanceMeters)
                            .coerceAtLeast(0.0)
                    )
                } else {
                    current
                }
            }
            userDao.upsertModalityProgress(updatedModalities)

            val monthPoints = (existingMonthlyHistory?.points ?: 0) + totalAwardedPoints
            val monthWorkoutsCount = (existingMonthlyHistory?.workoutsCount ?: 0) + 1
            val monthActiveMinutes = (existingMonthlyHistory?.activeMinutes ?: 0L) + activeMinutesDelta
            userDao.upsertMonthlyHistory(
                MonthlyHistoryEntity(
                    uid = uid,
                    monthKey = monthKey,
                    points = monthPoints,
                    workoutsCount = monthWorkoutsCount,
                    finalLeague = League.fromPoints(monthPoints).name,
                    activeMinutes = monthActiveMinutes,
                    finalGlobalRank = existingMonthlyHistory?.finalGlobalRank
                )
            )

            workoutDao.clearRoutePoints(workoutId)
            workoutDao.clearIntensitySamples(workoutId)

            if (!routineId.isNullOrBlank()) {
                if (modality == Modality.GYM) {
                    val existingRoutine = gymRoutineDao.getRoutineById(routineId)?.toDomain()
                    if (existingRoutine != null) {
                        val updatedRoutine = GymRoutineUpdater.mergeWorkoutIntoRoutine(
                            existing = existingRoutine,
                            performedExercises = gymExercises,
                            performedAtMillis = safeEndedAt
                        )
                        gymRoutineDao.upsertRoutine(updatedRoutine.toEntity())
                    } else {
                        gymRoutineDao.markPerformed(id = routineId, timestampMillis = safeEndedAt)
                    }
                } else {
                    gymRoutineDao.markPerformed(id = routineId, timestampMillis = safeEndedAt)
                }
            }

            workout
        }

        Result.success(savedWorkout)
    }

    /**
     * Atualiza a descrição do treino apenas se ainda não foi sincronizado (`syncStatus != SYNCED`),
     * alinhado à regra de imutabilidade em `firestore.rules`.
     */
    override suspend fun updateUnsyncedDescription(
        workoutId: String,
        description: String
    ): Result<Unit> = withContext(dispatchers.io) {
        val existing = workoutDao.getWorkoutById(workoutId)
            ?: return@withContext Result.failure(
                IllegalStateException("Treino não encontrado.")
            )
        if (existing.syncStatus == SyncStatus.SYNCED.name) {
            return@withContext Result.failure(
                IllegalStateException("Treinos já sincronizados são imutáveis.")
            )
        }
        val updatedRows = workoutDao.updateDescriptionIfUnsynced(
            id = workoutId,
            description = description.trim()
        )
        if (updatedRows <= 0) {
            return@withContext Result.failure(
                IllegalStateException("Não foi possível atualizar a descrição deste treino.")
            )
        }
        Result.success(Unit)
    }

    /** Dispara o agendamento único no WorkManager via [SyncScheduler] para enviar treinos `PENDING`. */
    override fun enqueueSync() {
        syncScheduler.enqueueWorkoutSync()
    }

    /**
     * Exclui localmente um treino ainda não sincronizado (`syncStatus != SYNCED`) e recalcula
     * em transação Room todos os agregados derivados (streak, `profileScore`, pontos mensais,
     * liga, XP por modalidade e `monthly_history`) a partir dos treinos restantes.
     */
    override suspend fun deleteUnsyncedWorkout(workoutId: String): Result<Unit> =
        withContext(dispatchers.io) {
            val existing = workoutDao.getWorkoutById(workoutId)
                ?: return@withContext Result.failure(
                    IllegalStateException("Treino não encontrado.")
                )
            if (existing.syncStatus == SyncStatus.SYNCED.name) {
                return@withContext Result.failure(
                    IllegalStateException("Treinos já sincronizados não podem ser excluídos.")
                )
            }

            val existingMonthlyHistory = userDao.observeMonthlyHistory(existing.uid)
                .first()
                .firstOrNull { it.monthKey == existing.monthKey }

            val zoneId = ZoneId.systemDefault()
            val today = LocalDate.now(zoneId)
            val activeMonthKey = DateTimeKeys.currentMonthKey(zoneId)
            val now = System.currentTimeMillis()

            val deleted = database.withTransaction {
                val deletedRows = workoutDao.deleteIfUnsynced(workoutId)
                if (deletedRows <= 0) {
                    return@withTransaction false
                }

                workoutDao.clearRoutePoints(workoutId)
                workoutDao.clearIntensitySamples(workoutId)

                val uid = existing.uid
                val remaining = workoutDao
                    .getCompletedWorkoutsSince(uid = uid, fromEpochMillis = 0L)
                    .map { it.toDomain() }
                val remainingAsc = remaining.sortedBy { it.startedAt }

                var streak = UpdatedStreak(
                    currentStreak = 0,
                    bestStreak = 0,
                    lastWorkoutDate = ""
                )
                var hasAnyWorkout = false
                for (workout in remainingAsc) {
                    val workoutDate = Instant.ofEpochMilli(workout.startedAt)
                        .atZone(zoneId)
                        .toLocalDate()
                    streak = StreakCalculator.computeUpdatedStreak(
                        currentStreak = if (hasAnyWorkout) streak.currentStreak else 0,
                        bestStreak = if (hasAnyWorkout) streak.bestStreak else 0,
                        lastWorkoutDate = if (hasAnyWorkout) streak.lastWorkoutDate else null,
                        workoutDate = workoutDate
                    )
                    hasAnyWorkout = true
                }

                val currentMonthPoints = remaining
                    .filter { workout ->
                        val resolvedMonth = workout.monthKey.ifBlank {
                            DateTimeKeys.monthKeyFromEpochMillis(workout.startedAt, zoneId)
                        }
                        resolvedMonth == activeMonthKey
                    }
                    .sumOf { it.totalAwardedPoints }

                val totalWorkouts = remaining.size
                val totalPoints = remaining.sumOf { it.totalAwardedPoints.toLong() }
                val totalActiveMinutes = remaining.sumOf {
                    (it.activeDurationSec / 60L).coerceAtLeast(0L)
                }
                val lastBonusWeekKey = remaining
                    .filter { it.weeklyBonusAwarded > 0 }
                    .maxByOrNull { it.startedAt }
                    ?.weekKey
                    ?.takeIf { it.isNotBlank() }

                val profileScore = ProfileScoreCalculator.calculate(
                    workouts = remaining,
                    today = today,
                    zoneId = zoneId
                )

                val profile = userDao.getProfile(uid) ?: createFallbackProfile(uid, now, activeMonthKey)
                userDao.upsertProfile(
                    profile.copy(
                        profileScore = profileScore,
                        currentStreak = if (hasAnyWorkout) streak.currentStreak else 0,
                        bestStreak = if (hasAnyWorkout) streak.bestStreak else 0,
                        lastWorkoutDate = if (hasAnyWorkout) streak.lastWorkoutDate else null,
                        lastWeeklyBonusWeekKey = lastBonusWeekKey,
                        currentMonthKey = activeMonthKey,
                        currentMonthPoints = currentMonthPoints,
                        currentLeague = League.fromPoints(currentMonthPoints).name,
                        totalWorkouts = totalWorkouts,
                        totalPoints = totalPoints,
                        totalActiveMinutes = totalActiveMinutes,
                        updatedAt = now
                    )
                )

                val recalculatedModalities = Modality.entries.map { modality ->
                    val modalityWorkouts = remaining.filter { it.modality == modality }
                    val xp = modalityWorkouts.sumOf { it.points.toLong() }.coerceAtLeast(0L)
                    val count = modalityWorkouts.size
                    val minutes = modalityWorkouts.sumOf {
                        (it.activeDurationSec / 60L).coerceAtLeast(0L)
                    }
                    val distance = if (modality.usesLocation) {
                        modalityWorkouts.sumOf { it.distanceMeters.coerceAtLeast(0.0) }
                    } else {
                        0.0
                    }
                    ModalityProgressEntity(
                        uid = uid,
                        modality = modality.name,
                        xp = xp,
                        level = LevelCalculator.levelFor(xp = xp, workoutsCount = count),
                        workoutsCount = count,
                        totalMinutes = minutes,
                        totalDistanceMeters = distance
                    )
                }
                userDao.upsertModalityProgress(recalculatedModalities)

                val deletedTotalPoints = (existing.points + existing.weeklyBonusAwarded).coerceAtLeast(0)
                val deletedActiveMinutes = (existing.activeDurationSec / 60L).coerceAtLeast(0L)
                val remainingInAffectedMonth = remaining.filter { workout ->
                    val resolvedMonth = workout.monthKey.ifBlank {
                        DateTimeKeys.monthKeyFromEpochMillis(workout.startedAt, zoneId)
                    }
                    resolvedMonth == existing.monthKey
                }
                val updatedMonthPoints = if (existingMonthlyHistory != null) {
                    (existingMonthlyHistory.points - deletedTotalPoints).coerceAtLeast(
                        remainingInAffectedMonth.sumOf { it.totalAwardedPoints }
                    )
                } else {
                    remainingInAffectedMonth.sumOf { it.totalAwardedPoints }
                }
                val updatedMonthCount = if (existingMonthlyHistory != null) {
                    (existingMonthlyHistory.workoutsCount - 1).coerceAtLeast(remainingInAffectedMonth.size)
                } else {
                    remainingInAffectedMonth.size
                }
                val updatedMonthMinutes = if (existingMonthlyHistory != null) {
                    (existingMonthlyHistory.activeMinutes - deletedActiveMinutes).coerceAtLeast(
                        remainingInAffectedMonth.sumOf { (it.activeDurationSec / 60L).coerceAtLeast(0L) }
                    )
                } else {
                    remainingInAffectedMonth.sumOf { (it.activeDurationSec / 60L).coerceAtLeast(0L) }
                }

                userDao.upsertMonthlyHistory(
                    MonthlyHistoryEntity(
                        uid = uid,
                        monthKey = existing.monthKey,
                        points = updatedMonthPoints,
                        workoutsCount = updatedMonthCount,
                        finalLeague = League.fromPoints(updatedMonthPoints).name,
                        activeMinutes = updatedMonthMinutes,
                        finalGlobalRank = existingMonthlyHistory?.finalGlobalRank
                    )
                )

                true
            }

            if (!deleted) {
                Result.failure(
                    IllegalStateException("Treino já sincronizado ou não encontrado.")
                )
            } else {
                Result.success(Unit)
            }
        }

    private suspend fun resolveActiveUid(): String? =
        firebaseAuth.currentUser?.uid ?: preferencesDataStore.getActiveUid()

    private fun createFallbackProfile(
        uid: String,
        now: Long,
        activeMonthKey: String
    ): UserProfileEntity = UserProfileEntity(
        uid = uid,
        displayName = firebaseAuth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: "Atleta MoviClub",
        username = "",
        photoUrl = firebaseAuth.currentUser?.photoUrl?.toString(),
        profileScore = 0,
        currentStreak = 0,
        bestStreak = 0,
        lastWorkoutDate = null,
        weeklyGoalType = WeeklyGoalType.WORKOUTS_COUNT.name,
        weeklyGoalTarget = GameRules.DEFAULT_WEEKLY_WORKOUTS_TARGET,
        lastWeeklyBonusWeekKey = null,
        currentMonthKey = activeMonthKey,
        currentMonthPoints = 0,
        currentLeague = League.BRONZE.name,
        totalWorkouts = 0,
        totalPoints = 0L,
        totalActiveMinutes = 0L,
        isPublicRanking = true,
        createdAt = now,
        updatedAt = now
    )
}
