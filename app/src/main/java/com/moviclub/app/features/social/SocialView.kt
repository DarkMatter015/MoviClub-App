package com.moviclub.app.features.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.FeedPost
import com.moviclub.app.core.domain.model.FeedReactionType
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.PostAchievementBadge
import com.moviclub.app.core.domain.model.PostVisibility
import com.moviclub.app.core.domain.model.SocialTab
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.social.components.FeedTabContent
import com.moviclub.app.features.social.components.FriendsTabContent
import com.moviclub.app.features.social.components.JoinGroupCodeSheet
import com.moviclub.app.features.social.components.MonthlyHistorySheet
import com.moviclub.app.features.social.components.RankingsTabContent
import com.moviclub.app.features.social.components.SocialOfflineBanner

/**
 * Tela principal do Hub Social com abas superiores (`Feed`, `Rankings`, `Amigos`),
 * banner de modo offline e modais de histórico mensal e entrada em grupo por código.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SocialView(
    uiState: SocialUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (SocialAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 24.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "COMUNIDADE",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Social",
                    style = MaterialTheme.typography.headlineMedium
                )
                if (!uiState.isOnline) {
                    SocialOfflineBanner(modifier = Modifier.padding(top = 4.dp))
                }
            }

            SecondaryTabRow(
                selectedTabIndex = uiState.selectedTab.ordinal,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
                indicator = {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(uiState.selectedTab.ordinal),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            ) {
                SocialTab.entries.forEach { tab ->
                    val selected = uiState.selectedTab == tab
                    Tab(
                        selected = selected,
                        onClick = { onAction(SocialAction.SelectTab(tab)) },
                        text = {
                            Text(
                                text = tab.title,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    )
                }
            }

            when (uiState.selectedTab) {
                SocialTab.FEED -> {
                    FeedTabContent(
                        posts = uiState.feedPosts,
                        selectedFilter = uiState.feedFilter,
                        isRefreshing = uiState.isFeedRefreshing,
                        isOnline = uiState.isOnline,
                        onSelectFilter = { onAction(SocialAction.SelectFeedFilter(it)) },
                        onRefresh = { onAction(SocialAction.RefreshFeed) },
                        onCreatePostClick = { onAction(SocialAction.OpenCreatePost) },
                        onReactionClick = { postId, reaction ->
                            onAction(SocialAction.TogglePostReaction(postId, reaction))
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                SocialTab.RANKINGS -> {
                    RankingsTabContent(
                        selectedScope = uiState.rankingScope,
                        entries = uiState.rankingEntries,
                        leagueSummary = uiState.leagueSummary,
                        effectiveStreak = uiState.effectiveStreak,
                        weeklyGoalType = uiState.weeklyGoalType,
                        weeklyGoalTarget = uiState.weeklyGoalTarget,
                        weeklyCurrentProgress = uiState.weeklyCurrentProgress,
                        currentUid = uiState.currentUid,
                        myGroups = uiState.myGroups,
                        publicGroups = uiState.publicGroups,
                        publicGroupQuery = uiState.publicGroupQuery,
                        isRefreshing = uiState.isRankingRefreshing,
                        isOnline = uiState.isOnline,
                        busyActionIds = uiState.busyActionIds,
                        onSelectScope = { onAction(SocialAction.SelectRankingScope(it)) },
                        onRefresh = { onAction(SocialAction.RefreshRankingsOrGroups) },
                        onOpenMonthlyHistory = { onAction(SocialAction.OpenMonthlyHistory) },
                        onCreateGroupClick = { onAction(SocialAction.OpenCreateGroup) },
                        onJoinByCodeClick = { onAction(SocialAction.OpenJoinGroupByCode) },
                        onPublicGroupQueryChanged = { onAction(SocialAction.PublicGroupQueryChanged(it)) },
                        onJoinPublicGroupClick = { onAction(SocialAction.JoinPublicGroup(it)) },
                        onOpenGroupDetailClick = { onAction(SocialAction.OpenGroupDetail(it)) },
                        modifier = Modifier.weight(1f)
                    )
                }

                SocialTab.FRIENDS -> {
                    FriendsTabContent(
                        friends = uiState.friends,
                        incomingRequests = uiState.incomingRequests,
                        searchQuery = uiState.userSearchQuery,
                        searchResults = uiState.userSearchResults,
                        isSearchingUsers = uiState.isSearchingUsers,
                        isRefreshing = uiState.isFriendsRefreshing,
                        isOnline = uiState.isOnline,
                        busyActionIds = uiState.busyActionIds,
                        onRefresh = { onAction(SocialAction.RefreshFriends) },
                        onSearchQueryChanged = { onAction(SocialAction.UserSearchQueryChanged(it)) },
                        onSendFriendRequest = { onAction(SocialAction.SendFriendRequest(it)) },
                        onRespondRequest = { requestId, accept ->
                            onAction(SocialAction.RespondFriendRequest(requestId, accept))
                        },
                        onRemoveFriend = { onAction(SocialAction.RemoveFriend(it)) },
                        onOpenChat = { onAction(SocialAction.OpenFriendChat(it)) },
                        onShareInvite = { onAction(SocialAction.ShareAppInvite) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (uiState.showMonthlyHistorySheet) {
        MonthlyHistorySheet(
            records = uiState.monthlyHistory,
            isLoading = uiState.isLoadingHistory,
            onDismiss = { onAction(SocialAction.DismissMonthlyHistory) }
        )
    }

    if (uiState.showJoinGroupSheet) {
        JoinGroupCodeSheet(
            codeInput = uiState.joinGroupCodeInput,
            isJoining = uiState.isJoiningGroup,
            onCodeChanged = { onAction(SocialAction.JoinGroupCodeChanged(it)) },
            onSubmit = { onAction(SocialAction.SubmitJoinGroupByCode) },
            onDismiss = { onAction(SocialAction.DismissJoinGroupByCode) }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SocialViewPreview() {
    MoviClubTheme {
        SocialView(
            uiState = SocialUiState(
                isOnline = true,
                selectedTab = SocialTab.FEED,
                feedPosts = listOf(
                    FeedPost(
                        id = "p1",
                        authorUid = "u1",
                        authorDisplayName = "Lucas Camargo",
                        authorUsername = "darkmatter",
                        authorPhotoUrl = null,
                        authorLeague = League.SILVER,
                        workoutId = "w1",
                        modality = Modality.RUNNING,
                        activeDurationSec = 1800L,
                        distanceMeters = 5200.0,
                        points = 260,
                        weeklyBonusAwarded = 100,
                        effectiveStreak = 5,
                        caption = "Corrida no fim da tarde!",
                        photoBase64 = null,
                        visibility = PostVisibility.PUBLIC,
                        badges = listOf(
                            PostAchievementBadge.WEEKLY_GOAL_BONUS,
                            PostAchievementBadge.STREAK_5_PLUS
                        ),
                        reactionCounts = mapOf(FeedReactionType.FIRE to 3),
                        currentUserReaction = FeedReactionType.FIRE,
                        createdAtMillis = System.currentTimeMillis() - 600_000L
                    )
                )
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onAction = {}
        )
    }
}
