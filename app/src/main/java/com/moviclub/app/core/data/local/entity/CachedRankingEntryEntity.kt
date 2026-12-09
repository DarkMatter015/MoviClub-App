package com.moviclub.app.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity

/**
 * Cache local de entradas de ranking (`cached_rankings`) particionado por `scope_key`
 * (ex.: global, liga, amigos ou grupo específico em um `monthKey`).
 */
@Entity(
    tableName = "cached_rankings",
    primaryKeys = ["scope_key", "uid"]
)
data class CachedRankingEntryEntity(
    @ColumnInfo(name = "scope_key")
    val scopeKey: String,
    @ColumnInfo(name = "uid")
    val uid: String,
    @ColumnInfo(name = "display_name")
    val displayName: String,
    @ColumnInfo(name = "username")
    val username: String,
    @ColumnInfo(name = "photo_url")
    val photoUrl: String?,
    @ColumnInfo(name = "points")
    val points: Int,
    @ColumnInfo(name = "workouts_count")
    val workoutsCount: Int,
    @ColumnInfo(name = "league")
    val league: String,
    @ColumnInfo(name = "position")
    val position: Int,
    @ColumnInfo(name = "cached_at")
    val cachedAt: Long
)
