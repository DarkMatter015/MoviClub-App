package com.moviclub.app.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Tabela temporária de amostras de intensidade (acelerômetro) durante uma gravação ativa.
 *
 * Vinculada por `ForeignKey` `CASCADE` a `workouts(id)` para sobreviver a reinícios do processo
 * e limpa após o fechamento do treino, quando a série é serializada em `intensitySamplesJson`.
 */
@Entity(
    tableName = "recording_intensity_samples",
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
data class RecordingIntensitySampleEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "workout_id")
    val workoutId: String,
    @ColumnInfo(name = "window_index")
    val windowIndex: Int,
    @ColumnInfo(name = "avg_magnitude")
    val avgMagnitude: Float,
    @ColumnInfo(name = "timestamp")
    val timestamp: Long
)
