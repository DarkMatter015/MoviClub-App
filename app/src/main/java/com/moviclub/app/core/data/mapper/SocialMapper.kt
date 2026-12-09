package com.moviclub.app.core.data.mapper

import com.moviclub.app.core.data.local.entity.CachedChatMessageEntity
import com.moviclub.app.core.data.local.entity.CachedFeedPostEntity
import com.moviclub.app.core.data.local.entity.CachedFriendEntity
import com.moviclub.app.core.data.local.entity.CachedGroupEntity
import com.moviclub.app.core.data.local.entity.CachedRankingEntryEntity
import com.moviclub.app.core.data.local.entity.MonthlyHistoryEntity
import com.moviclub.app.core.data.remote.dto.ChatMessageDto
import com.moviclub.app.core.data.remote.dto.FeedPostDto
import com.moviclub.app.core.data.remote.dto.FriendRequestDto
import com.moviclub.app.core.data.remote.dto.GroupDto
import com.moviclub.app.core.data.remote.dto.RankingEntryDto
import com.moviclub.app.core.data.remote.dto.UserProfileDto
import com.moviclub.app.core.domain.model.ChatMessage
import com.moviclub.app.core.domain.model.ChatReactionType
import com.moviclub.app.core.domain.model.FeedPost
import com.moviclub.app.core.domain.model.FeedReactionType
import com.moviclub.app.core.domain.model.FriendRequestItem
import com.moviclub.app.core.domain.model.FriendSummary
import com.moviclub.app.core.domain.model.GroupVisibility
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.MonthlyHistoryRecord
import com.moviclub.app.core.domain.model.PostAchievementBadge
import com.moviclub.app.core.domain.model.PostVisibility
import com.moviclub.app.core.domain.model.RankingEntry
import com.moviclub.app.core.domain.model.SocialGroup
import com.moviclub.app.core.util.DateTimeKeys
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Instância `Json` tolerante a chaves desconhecidas para serializar badges e mapas de reações em Room. */
private val socialJson = Json { ignoreUnknownKeys = true }

/** Converte um [UserProfileDto] de amigo em entidade de cache local (`cached_friends`). */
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

fun GroupDto.toDomainGroup(
    fallbackGroupId: String,
    currentUid: String?,
    currentUserRank: Int? = null
): SocialGroup = SocialGroup(
    id = id.ifBlank { fallbackGroupId },
    name = name.ifBlank { "Grupo MoviClub" },
    description = description,
    visibility = if (isPublic) GroupVisibility.PUBLIC else GroupVisibility.PRIVATE,
    inviteCode = inviteCode,
    ownerUid = ownerUid,
    membersCount = membersCount.coerceAtLeast(memberUids.size),
    isMember = currentUid != null && currentUid in memberUids,
    currentUserRank = currentUserRank
)

fun CachedGroupEntity.toDomain(): SocialGroup = SocialGroup(
    id = groupId,
    name = name,
    description = description,
    visibility = GroupVisibility.fromNameOrDefault(visibility),
    inviteCode = inviteCode,
    ownerUid = ownerUid,
    membersCount = membersCount,
    isMember = isMember,
    currentUserRank = currentUserRank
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

fun RankingEntryDto.toDomain(position: Int): RankingEntry = RankingEntry(
    uid = uid,
    position = position,
    displayName = displayName.ifBlank { "Atleta MoviClub" },
    username = username.trim().lowercase(),
    photoUrl = photoUrl,
    points = points.coerceAtLeast(0),
    workoutsCount = workoutsCount.coerceAtLeast(0),
    league = League.fromNameOrDefault(league)
)

fun CachedRankingEntryEntity.toDomain(): RankingEntry = RankingEntry(
    uid = uid,
    position = position,
    displayName = displayName,
    username = username,
    photoUrl = photoUrl,
    points = points,
    workoutsCount = workoutsCount,
    league = League.fromNameOrDefault(league)
)

fun MonthlyHistoryEntity.toDomain(): MonthlyHistoryRecord = MonthlyHistoryRecord(
    monthKey = monthKey,
    points = points,
    workoutsCount = workoutsCount,
    finalLeague = League.fromNameOrDefault(finalLeague),
    activeMinutes = activeMinutes,
    finalGlobalRank = finalGlobalRank
)

/**
 * Converte [CachedFriendEntity] em [FriendSummary], recalculando `effectiveStreak` e `trainedToday`
 * dinamicamente em relação à data local atual (sem depender de atualização do cache).
 */
fun CachedFriendEntity.toDomain(
    lastMessagePreview: String?,
    lastMessageAtMillis: Long?
): FriendSummary {
    val todayKey = DateTimeKeys.todayLocalDateKey()
    return FriendSummary(
        uid = friendUid,
        displayName = displayName,
        username = username,
        photoUrl = photoUrl,
        profileScore = profileScore,
        effectiveStreak = DateTimeKeys.effectiveStreak(currentStreak, lastWorkoutDate),
        trainedToday = lastWorkoutDate == todayKey,
        lastMessagePreview = lastMessagePreview,
        lastMessageAtMillis = lastMessageAtMillis
    )
}

fun FriendRequestDto.toDomain(fallbackId: String): FriendRequestItem = FriendRequestItem(
    id = id.ifBlank { fallbackId },
    fromUid = fromUid,
    fromDisplayName = fromDisplayName.ifBlank { "Atleta MoviClub" },
    fromUsername = fromUsername.trim().lowercase(),
    fromPhotoUrl = fromPhotoUrl,
    createdAtMillis = createdAt.toDate().time
)

fun FeedPostDto.toCacheEntity(
    fallbackId: String,
    cachedAt: Long
): CachedFeedPostEntity = CachedFeedPostEntity(
    id = id.ifBlank { fallbackId },
    authorUid = authorUid,
    authorDisplayName = authorDisplayName.ifBlank { "Atleta MoviClub" },
    authorUsername = authorUsername.trim().lowercase(),
    authorPhotoUrl = authorPhotoUrl,
    authorLeague = League.fromNameOrDefault(authorLeague).name,
    workoutId = workoutId,
    modality = Modality.fromNameOrDefault(modality).name,
    activeDurationSec = activeDurationSec.coerceAtLeast(0L),
    distanceMeters = distanceMeters.coerceAtLeast(0.0),
    caloriesKcal = caloriesKcal.coerceAtLeast(0),
    steps = steps.coerceAtLeast(0),
    averagePaceSecPerKm = averagePaceSecPerKm?.takeIf { it > 0 },
    totalVolumeKg = totalVolumeKg.coerceAtLeast(0.0),
    completedSetsCount = completedSetsCount.coerceAtLeast(0),
    exercisesCount = exercisesCount.coerceAtLeast(0),
    routineName = routineName?.takeIf { it.isNotBlank() },
    points = points.coerceAtLeast(0),
    weeklyBonusAwarded = weeklyBonusAwarded.coerceAtLeast(0),
    effectiveStreak = effectiveStreak.coerceAtLeast(0),
    caption = caption,
    photoBase64 = photoBase64,
    visibility = PostVisibility.fromNameOrDefault(visibility).name,
    badgesJson = socialJson.encodeToString(badges),
    reactionsJson = socialJson.encodeToString(reactions),
    createdAt = createdAt.toDate().time,
    cachedAt = cachedAt
)

/**
 * Converte [CachedFeedPostEntity] para [FeedPost], agregando o mapa `uid -> reactionName`
 * em contagem por [FeedReactionType] e destacando a reação do usuário autenticado.
 */
fun CachedFeedPostEntity.toDomain(currentUid: String?): FeedPost {
    val badgeCodes = runCatching {
        socialJson.decodeFromString<List<String>>(badgesJson)
    }.getOrDefault(emptyList())
    val reactionMap = runCatching {
        socialJson.decodeFromString<Map<String, String>>(reactionsJson)
    }.getOrDefault(emptyMap())

    val counts = mutableMapOf<FeedReactionType, Int>()
    reactionMap.values.forEach { raw ->
        FeedReactionType.fromNameOrNull(raw)?.let { type ->
            counts[type] = (counts[type] ?: 0) + 1
        }
    }
    val userReaction = currentUid?.let { uid ->
        FeedReactionType.fromNameOrNull(reactionMap[uid])
    }

    return FeedPost(
        id = id,
        authorUid = authorUid,
        authorDisplayName = authorDisplayName,
        authorUsername = authorUsername,
        authorPhotoUrl = authorPhotoUrl,
        authorLeague = League.fromNameOrDefault(authorLeague),
        workoutId = workoutId,
        modality = Modality.fromNameOrDefault(modality),
        activeDurationSec = activeDurationSec,
        distanceMeters = distanceMeters,
        caloriesKcal = caloriesKcal,
        steps = steps,
        averagePaceSecPerKm = averagePaceSecPerKm,
        totalVolumeKg = totalVolumeKg,
        completedSetsCount = completedSetsCount,
        exercisesCount = exercisesCount,
        routineName = routineName,
        points = points,
        weeklyBonusAwarded = weeklyBonusAwarded,
        effectiveStreak = effectiveStreak,
        caption = caption,
        photoBase64 = photoBase64,
        visibility = PostVisibility.fromNameOrDefault(visibility),
        badges = badgeCodes.mapNotNull { PostAchievementBadge.fromCodeOrNull(it) },
        reactionCounts = counts,
        currentUserReaction = userReaction,
        createdAtMillis = createdAt
    )
}

fun ChatMessageDto.toCacheEntity(
    fallbackId: String,
    fallbackChatId: String
): CachedChatMessageEntity = CachedChatMessageEntity(
    id = id.ifBlank { fallbackId },
    chatId = chatId.ifBlank { fallbackChatId },
    senderUid = senderUid,
    text = text,
    reactionsJson = socialJson.encodeToString(reactions),
    createdAt = createdAt.toDate().time
)

fun CachedChatMessageEntity.toDomain(currentUid: String?): ChatMessage {
    val reactionMap = runCatching {
        socialJson.decodeFromString<Map<String, String>>(reactionsJson)
    }.getOrDefault(emptyMap())

    val counts = mutableMapOf<ChatReactionType, Int>()
    reactionMap.values.forEach { raw ->
        ChatReactionType.fromNameOrNull(raw)?.let { type ->
            counts[type] = (counts[type] ?: 0) + 1
        }
    }
    val userReaction = currentUid?.let { uid ->
        ChatReactionType.fromNameOrNull(reactionMap[uid])
    }

    return ChatMessage(
        id = id,
        chatId = chatId,
        senderUid = senderUid,
        text = text,
        reactionCounts = counts,
        currentUserReaction = userReaction,
        createdAtMillis = createdAt
    )
}

fun decodeReactionsJson(reactionsJson: String): Map<String, String> =
    runCatching { socialJson.decodeFromString<Map<String, String>>(reactionsJson) }
        .getOrDefault(emptyMap())

fun encodeReactionsJson(reactions: Map<String, String>): String =
    socialJson.encodeToString(reactions)
