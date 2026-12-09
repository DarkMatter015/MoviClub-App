package com.moviclub.app.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Cache local de leitura dos amigos do usuário (`cached_friends`).
 *
 * Hidratado a partir de `users/{uid}/friends` + `users/{friendUid}` no Firestore; `cached_at`
 * registra o instante da última atualização remota para exibição offline imediata.
 */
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
