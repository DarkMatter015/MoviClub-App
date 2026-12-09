package com.moviclub.app.core.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import com.moviclub.app.core.data.local.entity.RecordingIntensitySampleEntity
import com.moviclub.app.core.data.local.entity.RecordingRoutePointEntity
import com.moviclub.app.core.data.local.entity.WorkoutEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO central de treinos e pontos temporários de gravação no Room.
 *
 * Gerencia três responsabilidades críticas do fluxo offline-first:
 * - **Consultas de histórico e metas**: treinos `COMPLETED` por modalidade, semana ou janela de tempo.
 * - **Fila e máquina de estados de sincronização**: consultas de `PENDING`/`FAILED`, reset manual
 *   de falhas e transições em `updateSyncStatus` (`PENDING` -> `SYNCING` -> `SYNCED`/`FAILED`).
 * - **Proteção de imutabilidade**: edição de descrição e exclusão exigem `sync_status != 'SYNCED'`,
 *   espelhando as regras do Firestore (`allow update: if false; allow delete: if false;`).
 */
@Dao
interface WorkoutDao {

    @Query(
        "SELECT * FROM workouts " +
            "WHERE uid = :uid AND status = 'COMPLETED' " +
            "AND (:modality IS NULL OR modality = :modality) " +
            "ORDER BY started_at DESC"
    )
    fun observeCompletedWorkouts(
        uid: String,
        modality: String? = null
    ): Flow<List<WorkoutEntity>>

    @Query(
        "SELECT * FROM workouts " +
            "WHERE uid = :uid AND status = 'COMPLETED' AND week_key = :weekKey " +
            "ORDER BY started_at DESC"
    )
    fun observeWorkoutsByWeek(uid: String, weekKey: String): Flow<List<WorkoutEntity>>

    @Query(
        "SELECT * FROM workouts " +
            "WHERE uid = :uid AND status = 'COMPLETED' AND started_at >= :fromEpochMillis " +
            "ORDER BY started_at DESC"
    )
    fun observeWorkoutsSince(uid: String, fromEpochMillis: Long): Flow<List<WorkoutEntity>>

    @Query(
        "SELECT * FROM workouts " +
            "WHERE uid = :uid AND status = 'COMPLETED' AND started_at >= :fromEpochMillis " +
            "ORDER BY started_at DESC"
    )
    suspend fun getCompletedWorkoutsSince(uid: String, fromEpochMillis: Long): List<WorkoutEntity>

    @Query("SELECT * FROM workouts WHERE id = :id LIMIT 1")
    fun observeWorkoutById(id: String): Flow<WorkoutEntity?>

    @Query("SELECT * FROM workouts WHERE id = :id LIMIT 1")
    suspend fun getWorkoutById(id: String): WorkoutEntity?

    /** Observado pela UI para exibir badge/banner de pendências aguardando envio ao Firestore. */
    @Query(
        "SELECT COUNT(*) FROM workouts " +
            "WHERE status = 'COMPLETED' AND sync_status IN ('PENDING', 'FAILED')"
    )
    fun observePendingSyncCount(): Flow<Int>

    @Query(
        "SELECT COUNT(*) FROM workouts " +
            "WHERE status = 'COMPLETED' AND sync_status IN ('PENDING', 'FAILED')"
    )
    suspend fun getPendingSyncCount(): Int

    @Query(
        "SELECT * FROM workouts " +
            "WHERE status = 'COMPLETED' AND sync_status IN ('PENDING', 'SYNCING', 'FAILED') " +
            "ORDER BY started_at ASC"
    )
    fun observePendingAndFailedWorkouts(): Flow<List<WorkoutEntity>>

    /** Busca treinos elegíveis em ordem cronológica (`started_at ASC`) para preservar ordem de envio. */
    @Query(
        "SELECT * FROM workouts " +
            "WHERE status = 'COMPLETED' AND sync_status = 'PENDING' " +
            "ORDER BY started_at ASC"
    )
    suspend fun getPendingSyncWorkouts(): List<WorkoutEntity>

    /** Reenfileira treinos em `FAILED` quando o usuário aciona sincronização manual imediata. */
    @Query(
        "UPDATE workouts SET sync_status = 'PENDING', last_sync_error = NULL " +
            "WHERE status = 'COMPLETED' AND sync_status = 'FAILED'"
    )
    suspend fun resetFailedWorkoutsToPending()

    /** Detecta sessão `RECORDING` ou `PAUSED` interrompida por crash/process kill para recuperação. */
    @Query(
        "SELECT * FROM workouts " +
            "WHERE uid = :uid AND status IN ('RECORDING', 'PAUSED') " +
            "ORDER BY started_at DESC LIMIT 1"
    )
    suspend fun getActiveOrInterruptedWorkout(uid: String): WorkoutEntity?

    @Upsert
    suspend fun upsertWorkout(entity: WorkoutEntity)

    @Upsert
    suspend fun upsertWorkouts(entities: List<WorkoutEntity>)

    /** Atualiza a descrição apenas enquanto o treino ainda não foi confirmado no Firestore. */
    @Query(
        "UPDATE workouts SET description = :description " +
            "WHERE id = :id AND sync_status != 'SYNCED'"
    )
    suspend fun updateDescriptionIfUnsynced(id: String, description: String): Int

    /** Exclui o treino localmente apenas se `sync_status != 'SYNCED'`, retornando linhas afetadas. */
    @Query("DELETE FROM workouts WHERE id = :id AND sync_status != 'SYNCED'")
    suspend fun deleteIfUnsynced(id: String): Int

    /** Atualiza o estado da máquina de sync (`PENDING`/`SYNCING`/`SYNCED`/`FAILED`) e metadados. */
    @Query(
        "UPDATE workouts SET sync_status = :status, sync_attempts = :attempts, " +
            "last_sync_error = :error, synced_at = :syncedAt " +
            "WHERE id = :id"
    )
    suspend fun updateSyncStatus(
        id: String,
        status: String,
        attempts: Int,
        error: String?,
        syncedAt: Long?
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoutePoint(point: RecordingRoutePointEntity)

    @Query("SELECT * FROM recording_route_points WHERE workout_id = :workoutId ORDER BY timestamp ASC")
    suspend fun getRoutePoints(workoutId: String): List<RecordingRoutePointEntity>

    @Query("DELETE FROM recording_route_points WHERE workout_id = :workoutId")
    suspend fun clearRoutePoints(workoutId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIntensitySample(sample: RecordingIntensitySampleEntity)

    @Query(
        "SELECT * FROM recording_intensity_samples " +
            "WHERE workout_id = :workoutId ORDER BY window_index ASC"
    )
    suspend fun getIntensitySamples(workoutId: String): List<RecordingIntensitySampleEntity>

    @Query("DELETE FROM recording_intensity_samples WHERE workout_id = :workoutId")
    suspend fun clearIntensitySamples(workoutId: String)
}
