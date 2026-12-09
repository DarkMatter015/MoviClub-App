package com.moviclub.app.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Entidade Room que representa um treino no banco local (tabela `workouts`).
 *
 * Modela dois ciclos de vida distintos:
 * - **Gravação (`status`)**: `RECORDING` / `PAUSED` (durante captura em foreground, permitindo
 *   recuperação após crash) -> `COMPLETED` (após finalização em [WorkoutRepositoryImpl]).
 * - **Sincronização (`sync_status`)**: `PENDING` -> `SYNCING` -> `SYNCED` ou `FAILED`.
 *   Enquanto `sync_status != 'SYNCED'`, o usuário ainda pode editar descrição ou excluir o treino
 *   localmente; após `SYNCED`, o registro torna-se imutável como no Firestore.
 *
 * Índices compostos em `(uid, started_at DESC)`, `sync_status`, `month_key` e `week_key`
 * otimizam respectivamente o histórico, a fila do [SyncWorkoutWorker] e os cálculos de metas.
 */
@Entity(
    tableName = "workouts",
    indices = [
        Index(value = ["uid", "started_at"], orders = [Index.Order.ASC, Index.Order.DESC]),
        Index(value = ["sync_status"]),
        Index(value = ["month_key"]),
        Index(value = ["week_key"])
    ]
)
data class WorkoutEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "uid")
    val uid: String,
    @ColumnInfo(name = "modality")
    val modality: String,
    @ColumnInfo(name = "description")
    val description: String,
    @ColumnInfo(name = "started_at")
    val startedAt: Long,
    @ColumnInfo(name = "ended_at")
    val endedAt: Long?,
    @ColumnInfo(name = "duration_sec")
    val durationSec: Long,
    @ColumnInfo(name = "active_duration_sec")
    val activeDurationSec: Long,
    @ColumnInfo(name = "distance_meters")
    val distanceMeters: Double,
    @ColumnInfo(name = "steps")
    val steps: Int,
    @ColumnInfo(name = "avg_intensity")
    val avgIntensity: Float,
    @ColumnInfo(name = "max_intensity")
    val maxIntensity: Float,
    @ColumnInfo(name = "intensity_samples_json")
    val intensitySamplesJson: String,
    @ColumnInfo(name = "route_polyline")
    val routePolyline: String?,
    @ColumnInfo(name = "modality_weight")
    val modalityWeight: Double,
    @ColumnInfo(name = "points")
    val points: Int,
    @ColumnInfo(name = "weekly_bonus_awarded")
    val weeklyBonusAwarded: Int,
    @ColumnInfo(name = "month_key")
    val monthKey: String,
    @ColumnInfo(name = "week_key")
    val weekKey: String,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "sync_status")
    val syncStatus: String,
    @ColumnInfo(name = "sync_attempts")
    val syncAttempts: Int,
    @ColumnInfo(name = "last_sync_error")
    val lastSyncError: String?,
    @ColumnInfo(name = "synced_at")
    val syncedAt: Long?,
    @ColumnInfo(name = "calories_kcal")
    val caloriesKcal: Int = 0,
    @ColumnInfo(name = "gym_exercises_json")
    val gymExercisesJson: String = ""
)
