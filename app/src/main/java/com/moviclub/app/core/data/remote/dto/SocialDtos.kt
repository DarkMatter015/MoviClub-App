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

data class FeedPostDto(
    val id: String = "",
    val authorUid: String = "",
    val authorDisplayName: String = "",
    val authorUsername: String = "",
    val authorPhotoUrl: String? = null,
    val authorLeague: String = "BRONZE",
    val workoutId: String = "",
    val modality: String = "WALKING",
    val activeDurationSec: Long = 0L,
    val distanceMeters: Double = 0.0,
    val caloriesKcal: Int = 0,
    val steps: Int = 0,
    val averagePaceSecPerKm: Int? = null,
    val totalVolumeKg: Double = 0.0,
    val completedSetsCount: Int = 0,
    val exercisesCount: Int = 0,
    val routineName: String? = null,
    val points: Int = 0,
    val weeklyBonusAwarded: Int = 0,
    val effectiveStreak: Int = 0,
    val caption: String = "",
    val photoBase64: String? = null,
    val visibility: String = "FRIENDS",
    val badges: List<String> = emptyList(),
    val reactions: Map<String, String> = emptyMap(),
    val createdAt: Timestamp = Timestamp.now()
)

data class ChatThreadDto(
    val id: String = "",
    val participantUids: List<String> = emptyList(),
    val lastMessageText: String = "",
    val lastMessageSenderUid: String = "",
    val lastMessageAt: Timestamp = Timestamp.now()
)

data class ChatMessageDto(
    val id: String = "",
    val chatId: String = "",
    val senderUid: String = "",
    val text: String = "",
    val reactions: Map<String, String> = emptyMap(),
    val createdAt: Timestamp = Timestamp.now()
)
