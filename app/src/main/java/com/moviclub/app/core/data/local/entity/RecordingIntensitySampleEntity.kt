package com.moviclub.app.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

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
