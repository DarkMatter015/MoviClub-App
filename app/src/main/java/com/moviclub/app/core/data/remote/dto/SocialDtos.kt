package com.moviclub.app.core.data.remote.dto

import com.google.firebase.Timestamp

data class RankingEntryDto(
    val uid: String = "",
    val displayName: String = "",
    val username: String = "",
    val photoUrl: String? = null,
    val points: Int = 0,
    val workoutsCount: Int = 0,
    val league: String = "BRONZE",
    @field:JvmField
    val isPublic: Boolean = true,
    val updatedAt: Timestamp = Timestamp.now()
)

data class GroupDto(
    val id: String = "",
    val name: String = "",
    val nameLowercase: String = "",
    val description: String = "",
    @field:JvmField
    val isPublic: Boolean = false,
    val inviteCode: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val membersCount: Int = 1,
    val createdAt: Timestamp = Timestamp.now()
)

data class GroupInviteCodeDto(
    val inviteCode: String = "",
    val groupId: String = "",
    val ownerUid: String = "",
    val createdAt: Timestamp = Timestamp.now()
)

data class FriendLinkDto(
    val friendUid: String = "",
    val since: Timestamp = Timestamp.now()
)

data class FriendRequestDto(
    val id: String = "",
    val fromUid: String = "",
    val fromDisplayName: String = "",
    val fromUsername: String = "",
    val fromPhotoUrl: String? = null,
    val toUid: String = "",
    val status: String = "PENDING",
    val createdAt: Timestamp = Timestamp.now()
)
