package com.moviclub.app.features.home

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.SyncStatus
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.domain.model.Workout
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.home.components.ActiveFriendsSection
import com.moviclub.app.features.home.components.HomeTopBar
import com.moviclub.app.features.home.components.LastWorkoutCard
import com.moviclub.app.features.home.components.RankingStatusCard
import com.moviclub.app.features.home.components.SectionHeading
import com.moviclub.app.features.home.components.StartWorkoutHeroCard
import com.moviclub.app.features.home.components.WeeklyProgressCard
import com.moviclub.app.features.home.components.buildHomeHeroCopy

@Composable
fun HomeView(
    uiState: HomeUiState,
    onAction: (HomeAction) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item(key = "top_bar") {
            HomeTopBar(
                firstName = uiState.firstName,
                streakDays = uiState.effectiveStreak,
                trainedToday = uiState.trainedToday,
                pendingSyncCount = uiState.pendingSyncCount,
                onSyncClick = { onAction(HomeAction.OpenSyncQueue) }
            )
        }

        item(key = "hero_start_workout") {
            val heroColors = MoviClubTheme.colors
            val (heroHeadline, heroSubtitle) = buildHomeHeroCopy(uiState)
            MaterialTheme(
                colorScheme = MaterialTheme.colorScheme.copy(
                    primary = heroColors.heroSurface,
                    onPrimary = heroColors.onHeroSurface
                )
            ) {
                StartWorkoutHeroCard(
                    headline = heroHeadline,
                    subtitle = heroSubtitle,
                    onStartWorkoutClick = { onAction(HomeAction.OpenTraining) },
                    onQuickSelectModality = { modality -> onAction(HomeAction.QuickStartWorkout(modality)) },
                    modifier = Modifier.border(
                        width = 1.dp,
                        color = heroColors.heroBorder,
                        shape = RoundedCornerShape(20.dp)
                    )
                )
            }
        }

        item(key = "weekly_progress") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeading(eyebrow = "CONSTÂNCIA", title = "Sua semana")
                WeeklyProgressCard(
                    pointsToday = uiState.pointsToday,
                    activeMinutesToday = uiState.activeMinutesToday,
                    goalType = uiState.weeklyGoalType,
                    weeklyCompleted = uiState.weeklyCurrentProgress,
                    weeklyTarget = uiState.weeklyGoalTarget,
                    weeklyProgress = uiState.weeklyProgressFraction,
                    isGoalCompleted = uiState.isWeeklyGoalCompleted,
                    weekDays = uiState.weekDays
                )
            }
        }

        item(key = "ranking_status") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeading(eyebrow = "CLASSIFICAÇÃO", title = "Seu lugar no clube")
                RankingStatusCard(
                    ranking = uiState.ranking,
                    isOffline = uiState.isOffline,
                    cachedAtLabel = uiState.cachedAtTimeLabel,
                    onClick = { onAction(HomeAction.OpenRanking) }
                )
            }
        }

        item(key = "active_friends") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeading(eyebrow = "COMUNIDADE", title = "Amigos hoje")
                ActiveFriendsSection(
                    friends = uiState.friendsTrainedToday,
                    isOffline = uiState.isOffline,
                    cachedAtLabel = uiState.cachedAtTimeLabel,
                    onClick = { onAction(HomeAction.OpenFriends) }
                )
            }
        }

        item(key = "last_workout") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeading(eyebrow = "ATIVIDADE RECENTE", title = "Último treino")
                LastWorkoutCard(
                    workout = uiState.lastWorkout,
                    onClickWorkout = { id -> onAction(HomeAction.OpenWorkoutDetail(id)) }
                )
            }
        }
    }
}

@Preview(showBackground = true, heightDp = 1250)
@Composable
private fun HomeViewActivePreview() {
    MoviClubTheme {
        HomeView(
            uiState = HomeUiState(
                firstName = "Allan",
                effectiveStreak = 6,
                trainedToday = true,
                pendingSyncCount = 1,
                pointsToday = 145,
                activeMinutesToday = 42,
                weeklyGoalType = WeeklyGoalType.WORKOUTS_COUNT,
                weeklyCurrentProgress = 2,
                weeklyGoalTarget = 4,
                weekDays = listOf(
                    WeekDayStatus("S", hasWorkout = true, isToday = false),
                    WeekDayStatus("T", hasWorkout = false, isToday = false),
                    WeekDayStatus("Q", hasWorkout = true, isToday = true),
                    WeekDayStatus("Q", hasWorkout = false, isToday = false),
                    WeekDayStatus("S", hasWorkout = false, isToday = false),
                    WeekDayStatus("S", hasWorkout = false, isToday = false),
                    WeekDayStatus("D", hasWorkout = false, isToday = false)
                ),
                ranking = RankingSnapshotUi(League.SILVER, currentMonthPoints = 620, position = 4, pointsToNextPosition = 85),
                friendsTrainedToday = listOf(
                    ActiveFriendSummary("1", "Ana Paula"),
                    ActiveFriendSummary("2", "Lucas Lima"),
                    ActiveFriendSummary("3", "Bruno Costa"),
                    ActiveFriendSummary("4", "Carla Souza")
                ),
                lastWorkout = Workout(
                    id = "w1",
                    modality = Modality.RUNNING,
                    durationSeconds = 2_520,
                    distanceMeters = 5_200.0,
                    averageIntensity = 3.1,
                    startedAt = 1_764_669_600_000,
                    description = "Corrida no parque",
                    points = 145,
                    syncStatus = SyncStatus.PENDING
                )
            ),
            onAction = {}
        )
    }
}

@Preview(showBackground = true, heightDp = 1150)
@Composable
private fun HomeViewEmptyOfflinePreview() {
    MoviClubTheme {
        HomeView(
            uiState = HomeUiState(
                isOffline = true,
                cachedAtTimeLabel = "11:30"
            ),
            onAction = {}
        )
    }
}

@Preview(showBackground = true, heightDp = 1250)
@Composable
private fun HomeViewDarkPreview() {
    MoviClubTheme(darkTheme = true) {
        HomeView(
            uiState = HomeUiState(
                firstName = "Allan",
                effectiveStreak = 6,
                trainedToday = true,
                pendingSyncCount = 1,
                pointsToday = 145,
                activeMinutesToday = 42,
                weeklyGoalType = WeeklyGoalType.WORKOUTS_COUNT,
                weeklyCurrentProgress = 2,
                weeklyGoalTarget = 4,
                weekDays = listOf(
                    WeekDayStatus("S", hasWorkout = true, isToday = false),
                    WeekDayStatus("T", hasWorkout = false, isToday = false),
                    WeekDayStatus("Q", hasWorkout = true, isToday = true),
                    WeekDayStatus("Q", hasWorkout = false, isToday = false),
                    WeekDayStatus("S", hasWorkout = false, isToday = false),
                    WeekDayStatus("S", hasWorkout = false, isToday = false),
                    WeekDayStatus("D", hasWorkout = false, isToday = false)
                ),
                ranking = RankingSnapshotUi(League.SILVER, currentMonthPoints = 620, position = 4, pointsToNextPosition = 85),
                friendsTrainedToday = listOf(
                    ActiveFriendSummary("1", "Ana Paula"),
                    ActiveFriendSummary("2", "Lucas Lima")
                )
            ),
            onAction = {}
        )
    }
}