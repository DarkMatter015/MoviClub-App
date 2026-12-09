package com.moviclub.app.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Cache local dos grupos sociais (`cached_groups`).
 *
 * Os registros com `is_member = 1` também alimentam o fan-out de rankings de grupo executado
 * no Estágio 2 do [SyncWorkoutWorker] após sincronizar um treino.
 */
@Entity(tableName = "cached_groups")
data class CachedGroupEntity(
    @PrimaryKey
    @ColumnInfo(name = "group_id")
    val groupId: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "description")
    val description: String,
    @ColumnInfo(name = "visibility")
    val visibility: String,
    @ColumnInfo(name = "invite_code")
    val inviteCode: String,
    @ColumnInfo(name = "owner_uid")
    val ownerUid: String,
    @ColumnInfo(name = "members_count")
    val membersCount: Int,
    @ColumnInfo(name = "is_member")
    val isMember: Boolean,
    @ColumnInfo(name = "current_user_rank")
    val currentUserRank: Int?,
    @ColumnInfo(name = "cached_at")
    val cachedAt: Long
)
