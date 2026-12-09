package com.moviclub.app.core.domain.model

/** Modelos de domínio da camada social (feed, rankings, ligas, grupos, amizades e chat). */

/** Abas internas da tela Social sincronizadas com argumento de rota (`?tab=`). */
enum class SocialTab(val queryValue: String, val title: String) {
    FEED("feed", "Feed"),
    RANKINGS("rankings", "Rankings"),
    FRIENDS("friends", "Amigos");

    companion object {
        fun fromRouteArg(value: String?): SocialTab =
            entries.firstOrNull { it.queryValue.equals(value?.trim(), ignoreCase = true) } ?: FEED
    }
}

enum class FeedFilter(val label: String) {
    ALL("Todos"),
    FRIENDS("Amigos")
}

enum class PostVisibility(val label: String) {
    PUBLIC("Público"),
    FRIENDS("Somente Amigos");

    companion object {
        fun fromNameOrDefault(value: String?): PostVisibility =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: FRIENDS
    }
}

enum class FeedReactionType(val emoji: String, val accessibilityLabel: String) {
    FIRE("🔥", "Fogo"),
    MUSCLE("💪", "Força"),
    CLAP("👏", "Palmas"),
    HEART("❤️", "Amei"),
    TROPHY("🏆", "Troféu"),
    BOLT("⚡", "Energia"),
    LAUGH("😂", "Risada"),
    THUMBS_UP("👍", "Curti");

    companion object {
        fun fromNameOrNull(value: String?): FeedReactionType? =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
    }
}

enum class ChatReactionType(val emoji: String, val accessibilityLabel: String) {
    FIRE("🔥", "Fogo"),
    MUSCLE("💪", "Força"),
    CLAP("👏", "Palmas"),
    HEART("❤️", "Amei"),
    TROPHY("🏆", "Troféu"),
    BOLT("⚡", "Energia"),
    LAUGH("😂", "Risada"),
    THUMBS_UP("👍", "Curti");

    companion object {
        fun fromNameOrNull(value: String?): ChatReactionType? =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
    }
}

/** Badges automáticos exibidos nos posts do feed conforme conquistas obtidas no treino. */
enum class PostAchievementBadge(val code: String, val label: String) {
    WEEKLY_GOAL_BONUS("WEEKLY_GOAL_BONUS", "Meta Semanal +100 pts"),
    STREAK_5_PLUS("STREAK_5_PLUS", "Ofensiva 5+ Dias"),
    STREAK_ACTIVE("STREAK_ACTIVE", "Ofensiva Ativa"),
    HIGH_SCORE_SESSION("HIGH_SCORE_SESSION", "Sessão 250+ pts"),
    ENDURANCE_45M("ENDURANCE_45M", "Resistência 45m+"),
    DISTANCE_5K("DISTANCE_5K", "5 km+ Conquistados");

    companion object {
        fun fromCodeOrNull(value: String?): PostAchievementBadge? =
            entries.firstOrNull { it.code.equals(value, ignoreCase = true) }
    }
}

enum class RankingScope(val label: String) {
    MY_LEAGUE("Minha Liga"),
    FRIENDS("Amigos"),
    GLOBAL("Global"),
    GROUPS("Grupos")
}

/** Estado da relação entre o usuário autenticado e outro usuário na busca social. */
enum class RelationshipState {
    NONE,
    OUTGOING_PENDING,
    INCOMING_PENDING,
    ALREADY_FRIEND
}

/** Publicação de treino compartilhada no feed social, com foto compactada em Base64 e reações agregadas. */
data class FeedPost(
    val id: String,
    val authorUid: String,
    val authorDisplayName: String,
    val authorUsername: String,
    val authorPhotoUrl: String?,
    val authorLeague: League,
    val workoutId: String,
    val modality: Modality,
    val activeDurationSec: Long,
    val distanceMeters: Double,
    val caloriesKcal: Int = 0,
    val steps: Int = 0,
    val averagePaceSecPerKm: Int? = null,
    val totalVolumeKg: Double = 0.0,
    val completedSetsCount: Int = 0,
    val exercisesCount: Int = 0,
    val routineName: String? = null,
    val points: Int,
    val weeklyBonusAwarded: Int,
    val effectiveStreak: Int,
    val caption: String,
    val photoBase64: String?,
    val visibility: PostVisibility,
    val badges: List<PostAchievementBadge>,
    val reactionCounts: Map<FeedReactionType, Int>,
    val currentUserReaction: FeedReactionType?,
    val createdAtMillis: Long
)

data class RankingEntry(
    val uid: String,
    val position: Int,
    val displayName: String,
    val username: String,
    val photoUrl: String?,
    val points: Int,
    val workoutsCount: Int,
    val league: League
)

data class MonthlyHistoryRecord(
    val monthKey: String,
    val points: Int,
    val workoutsCount: Int,
    val finalLeague: League,
    val activeMinutes: Long,
    val finalGlobalRank: Int?
)

/** Sumário computado para exibir progresso na liga atual, rival acima e dias até o fechamento mensal. */
data class LeagueProgressSummary(
    val currentLeague: League,
    val currentPoints: Int,
    val nextLeague: League?,
    val pointsToNextLeague: Int,
    val progressFraction: Float,
    val userRank: Int?,
    val rivalCallout: String,
    val daysUntilMonthlyReset: Int,
    val monthDisplayTitle: String
)

data class SocialGroup(
    val id: String,
    val name: String,
    val description: String,
    val visibility: GroupVisibility,
    val inviteCode: String,
    val ownerUid: String,
    val membersCount: Int,
    val isMember: Boolean,
    val currentUserRank: Int?
)

data class GroupDetail(
    val group: SocialGroup,
    val entries: List<RankingEntry>,
    val currentUserEntry: RankingEntry?
)

data class FriendSummary(
    val uid: String,
    val displayName: String,
    val username: String,
    val photoUrl: String?,
    val profileScore: Int,
    val effectiveStreak: Int,
    val trainedToday: Boolean,
    val lastMessagePreview: String?,
    val lastMessageAtMillis: Long?
)

data class FriendRequestItem(
    val id: String,
    val fromUid: String,
    val fromDisplayName: String,
    val fromUsername: String,
    val fromPhotoUrl: String?,
    val createdAtMillis: Long
)

data class UserSearchResult(
    val uid: String,
    val displayName: String,
    val username: String,
    val photoUrl: String?,
    val profileScore: Int,
    val currentLeague: League,
    val relationshipState: RelationshipState
)

data class ChatMessage(
    val id: String,
    val chatId: String,
    val senderUid: String,
    val text: String,
    val reactionCounts: Map<ChatReactionType, Int>,
    val currentUserReaction: ChatReactionType?,
    val createdAtMillis: Long
)
