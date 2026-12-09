package com.moviclub.app.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Tabela temporária de pontos GPS coletados durante uma gravação ativa de caminhada/corrida.
 *
 * Possui `ForeignKey` `CASCADE` para `workouts(id)` e é esvaziada assim que o treino é
 * finalizado e os pontos são compactados em `WorkoutEntity.routePolyline`.
 */
@Entity(
    tableName = "recording_route_points",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutEntity::class,
            parentColumns = ["id"],
            childColumns = ["workout_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["workout_id"])]
)
data class RecordingRoutePointEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "workout_id")
    val workoutId: String,
    @ColumnInfo(name = "latitude")
    val latitude: Double,
    @ColumnInfo(name = "longitude")
    val longitude: Double,
    @ColumnInfo(name = "accuracy_meters")
    val accuracyMeters: Float,
    @ColumnInfo(name = "timestamp")
    val timestamp: Long
)
