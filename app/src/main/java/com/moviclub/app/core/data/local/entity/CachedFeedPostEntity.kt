package com.moviclub.app.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Cache local das postagens do feed social (`cached_feed_posts`).
 *
 * Listas/mapas (`badges_json`, `reactions_json`) são armazenados em JSON para evitar tabelas
 * auxiliares em um cache estritamente read-through.
 */
@Entity(tableName = "cached_feed_posts")
data class CachedFeedPostEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "author_uid")
    val authorUid: String,
    @ColumnInfo(name = "author_display_name")
    val authorDisplayName: String,
    @ColumnInfo(name = "author_username")
    val authorUsername: String,
    @ColumnInfo(name = "author_photo_url")
    val authorPhotoUrl: String?,
    @ColumnInfo(name = "author_league")
    val authorLeague: String,
    @ColumnInfo(name = "workout_id")
    val workoutId: String,
    @ColumnInfo(name = "modality")
    val modality: String,
    @ColumnInfo(name = "active_duration_sec")
    val activeDurationSec: Long,
    @ColumnInfo(name = "distance_meters")
    val distanceMeters: Double,
    @ColumnInfo(name = "calories_kcal")
    val caloriesKcal: Int,
    @ColumnInfo(name = "steps")
    val steps: Int,
    @ColumnInfo(name = "average_pace_sec_per_km")
    val averagePaceSecPerKm: Int?,
    @ColumnInfo(name = "total_volume_kg")
    val totalVolumeKg: Double,
    @ColumnInfo(name = "completed_sets_count")
    val completedSetsCount: Int,
    @ColumnInfo(name = "exercises_count")
    val exercisesCount: Int,
    @ColumnInfo(name = "routine_name")
    val routineName: String?,
    @ColumnInfo(name = "points")
    val points: Int,
    @ColumnInfo(name = "weekly_bonus_awarded")
    val weeklyBonusAwarded: Int,
    @ColumnInfo(name = "effective_streak")
    val effectiveStreak: Int,
    @ColumnInfo(name = "caption")
    val caption: String,
    @ColumnInfo(name = "photo_base64")
    val photoBase64: String?,
    @ColumnInfo(name = "visibility")
    val visibility: String,
    @ColumnInfo(name = "badges_json")
    val badgesJson: String,
    @ColumnInfo(name = "reactions_json")
    val reactionsJson: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "cached_at")
    val cachedAt: Long
)
