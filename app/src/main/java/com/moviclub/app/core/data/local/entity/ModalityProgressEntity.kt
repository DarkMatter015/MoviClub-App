package com.moviclub.app.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "modality_progress",
    primaryKeys = ["uid", "modality"],
    foreignKeys = [
        ForeignKey(
            entity = UserProfileEntity::class,
            parentColumns = ["uid"],
            childColumns = ["uid"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["uid"])]
)
data class ModalityProgressEntity(
    @ColumnInfo(name = "uid")
    val uid: String,
    @ColumnInfo(name = "modality")
    val modality: String,
    @ColumnInfo(name = "xp")
    val xp: Long,
    @ColumnInfo(name = "level")
    val level: Int,
    @ColumnInfo(name = "workouts_count")
    val workoutsCount: Int,
    @ColumnInfo(name = "total_minutes")
    val totalMinutes: Long,
    @ColumnInfo(name = "total_distance_meters")
    val totalDistanceMeters: Double
)
