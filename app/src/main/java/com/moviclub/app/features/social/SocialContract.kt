package com.moviclub.app.features.social

import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.FeedFilter
import com.moviclub.app.core.domain.model.FeedPost
import com.moviclub.app.core.domain.model.FeedReactionType
import com.moviclub.app.core.domain.model.FriendRequestItem
import com.moviclub.app.core.domain.model.FriendSummary
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.LeagueProgressSummary
import com.moviclub.app.core.domain.model.MonthlyHistoryRecord
import com.moviclub.app.core.domain.model.RankingEntry
import com.moviclub.app.core.domain.model.RankingScope
import com.moviclub.app.core.domain.model.SocialGroup
import com.moviclub.app.core.domain.model.SocialTab
import com.moviclub.app.core.domain.model.UserSearchResult
import com.moviclub.app.core.domain.model.WeeklyGoalType

/**
 * Estado unificado da tela principal da aba Social (Feed, Rankings/Grupos e Amigos).
 */
data class SocialUiState(
    val isOnline: Boolean = true,
    val selectedTab: SocialTab = SocialTab.FEED,
    val currentUid: String = "",
    val currentUsername: String = "",
    // Feed
    val feedFilter: FeedFilter = FeedFilter.ALL,
    val feedPosts: List<FeedPost> = emptyList(),
    val isFeedRefreshing: Boolean = false,
    // Rankings & Gamification
    val rankingScope: RankingScope = RankingScope.MY_LEAGUE,
    val rankingEntries: List<RankingEntry> = emptyList(),
    val leagueSummary: LeagueProgressSummary = LeagueProgressSummary(
        currentLeague = League.BRONZE,
        currentPoints = 0,
        nextLeague = League.SILVER,
        pointsToNextLeague = GameRules.SILVER_MIN_POINTS,
        progressFraction = 0f,
        userRank = null,
        rivalCallout = "Registre um treino para pontuar e entrar na temporada!",
        daysUntilMonthlyReset = 1,
        monthDisplayTitle = ""
    ),
    val effectiveStreak: Int = 0,
    val weeklyGoalType: WeeklyGoalType = WeeklyGoalType.WORKOUTS_COUNT,
    val weeklyGoalTarget: Int = GameRules.DEFAULT_WEEKLY_WORKOUTS_TARGET,
    val weeklyCurrentProgress: Int = 0,
    val isRankingRefreshing: Boolean = false,
    val monthlyHistory: List<MonthlyHistoryRecord> = emptyList(),
    val showMonthlyHistorySheet: Boolean = false,
    val isLoadingHistory: Boolean = false,
    // Groups
    val myGroups: List<SocialGroup> = emptyList(),
    val publicGroups: List<SocialGroup> = emptyList(),
    val publicGroupQuery: String = "",
    val isSearchingGroups: Boolean = false,
    val showJoinGroupSheet: Boolean = false,
    val joinGroupCodeInput: String = "",
    val isJoiningGroup: Boolean = false,
    // Friends
    val friends: List<FriendSummary> = emptyList(),
    val incomingRequests: List<FriendRequestItem> = emptyList(),
    val userSearchQuery: String = "",
    val userSearchResults: List<UserSearchResult> = emptyList(),
    val isSearchingUsers: Boolean = false,
    val isFriendsRefreshing: Boolean = false,
    val busyActionIds: Set<String> = emptySet()
)

/** Ações de usuário disparadas pelo Hub Social e suas sub-abas. */
sealed interface SocialAction {
    data class SelectTab(val tab: SocialTab) : SocialAction

    // Feed
    data class SelectFeedFilter(val filter: FeedFilter) : SocialAction
    data object RefreshFeed : SocialAction
    data object OpenCreatePost : SocialAction
    data class TogglePostReaction(val postId: String, val reaction: FeedReactionType) : SocialAction

    // Rankings & Groups
    data class SelectRankingScope(val scope: RankingScope) : SocialAction
    data object RefreshRankingsOrGroups : SocialAction
    data object OpenMonthlyHistory : SocialAction
    data object DismissMonthlyHistory : SocialAction
    data object OpenCreateGroup : SocialAction
    data object OpenJoinGroupByCode : SocialAction
    data object DismissJoinGroupByCode : SocialAction
    data class JoinGroupCodeChanged(val code: String) : SocialAction
    data object SubmitJoinGroupByCode : SocialAction
    data class PublicGroupQueryChanged(val query: String) : SocialAction
    data class JoinPublicGroup(val groupId: String) : SocialAction
    data class OpenGroupDetail(val groupId: String) : SocialAction

    // Friends & Chat
    data object RefreshFriends : SocialAction
    data class UserSearchQueryChanged(val query: String) : SocialAction
    data class SendFriendRequest(val targetUid: String) : SocialAction
    data class RespondFriendRequest(val requestId: String, val accept: Boolean) : SocialAction
    data class RemoveFriend(val friendUid: String) : SocialAction
    data class OpenFriendChat(val friend: FriendSummary) : SocialAction
    data object ShareAppInvite : SocialAction
}

/** Efeitos colaterais únicos (navegação, share sheet e snackbars) consumidos pela rota. */
sealed interface SocialEffect {
    data object NavigateToCreatePost : SocialEffect
    data object NavigateToCreateGroup : SocialEffect
    data class NavigateToGroupDetail(val groupId: String) : SocialEffect
    data class NavigateToChat(
        val friendUid: String,
        val friendName: String,
        val friendUsername: String
    ) : SocialEffect
    data class LaunchShareInvite(val inviteText: String) : SocialEffect
    data class ShowMessage(val message: String) : SocialEffect
}
