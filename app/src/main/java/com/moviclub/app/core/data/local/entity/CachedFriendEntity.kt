package com.moviclub.app.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cached_friends")
data class CachedFriendEntity(
    @PrimaryKey
    @ColumnInfo(name = "friend_uid")
    val friendUid: String,
    @ColumnInfo(name = "display_name")
    val displayName: String,
    @ColumnInfo(name = "username")
    val username: String,
    @ColumnInfo(name = "photo_url")
    val photoUrl: String?,
    @ColumnInfo(name = "profile_score")
    val profileScore: Int,
    @ColumnInfo(name = "current_streak")
    val currentStreak: Int,
    @ColumnInfo(name = "last_workout_date")
    val lastWorkoutDate: String?,
    @ColumnInfo(name = "cached_at")
    val cachedAt: Long
)
