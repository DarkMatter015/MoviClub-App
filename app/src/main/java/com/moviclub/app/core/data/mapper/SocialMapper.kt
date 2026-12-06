package com.moviclub.app.core.data.mapper

import com.moviclub.app.core.data.local.entity.CachedFriendEntity
import com.moviclub.app.core.data.local.entity.CachedGroupEntity
import com.moviclub.app.core.data.local.entity.CachedRankingEntryEntity
import com.moviclub.app.core.data.remote.dto.GroupDto
import com.moviclub.app.core.data.remote.dto.RankingEntryDto
import com.moviclub.app.core.data.remote.dto.UserProfileDto
import com.moviclub.app.core.domain.model.GroupVisibility
import com.moviclub.app.core.domain.model.League

fun UserProfileDto.toCachedFriendEntity(
    fallbackUid: String,
    cachedAt: Long
): CachedFriendEntity = CachedFriendEntity(
    friendUid = uid.ifBlank { fallbackUid },
    displayName = displayName.ifBlank { "Atleta MoviClub" },
    username = username.trim().lowercase(),
    photoUrl = photoUrl,
    profileScore = profileScore.coerceIn(0, 100),
    currentStreak = currentStreak.coerceAtLeast(0),
    lastWorkoutDate = lastWorkoutDate,
    cachedAt = cachedAt
)

fun GroupDto.toCachedGroupEntity(
    fallbackGroupId: String,
    isMember: Boolean,
    currentUserRank: Int?,
    cachedAt: Long
): CachedGroupEntity = CachedGroupEntity(
    groupId = id.ifBlank { fallbackGroupId },
    name = name,
    description = description,
    visibility = if (isPublic) GroupVisibility.PUBLIC.name else GroupVisibility.PRIVATE.name,
    inviteCode = inviteCode,
    ownerUid = ownerUid,
    membersCount = membersCount.coerceAtLeast(memberUids.size),
    isMember = isMember,
    currentUserRank = currentUserRank,
    cachedAt = cachedAt
)

fun RankingEntryDto.toCacheEntity(
    scopeKey: String,
    position: Int,
    cachedAt: Long
): CachedRankingEntryEntity = CachedRankingEntryEntity(
    scopeKey = scopeKey,
    uid = uid,
    displayName = displayName.ifBlank { "Atleta MoviClub" },
    username = username.trim().lowercase(),
    photoUrl = photoUrl,
    points = points.coerceAtLeast(0),
    workoutsCount = workoutsCount.coerceAtLeast(0),
    league = League.fromNameOrDefault(league).name,
    position = position,
    cachedAt = cachedAt
)
