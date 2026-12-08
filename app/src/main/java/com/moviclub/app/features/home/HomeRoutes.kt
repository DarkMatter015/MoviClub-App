package com.moviclub.app.features.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.moviclub.app.core.domain.model.Modality

const val HOME_ROUTE = "home"

fun NavGraphBuilder.homeGraph(
    onStartWorkout: (Modality) -> Unit,
    onOpenTraining: () -> Unit,
    onOpenSyncQueue: () -> Unit,
    onOpenSocialRankings: () -> Unit,
    onOpenSocialFriends: () -> Unit,
    onOpenWorkoutDetail: (workoutId: String) -> Unit
) {
    composable(HOME_ROUTE) {
        HomeRoute(
            onStartWorkout = onStartWorkout,
            onOpenTraining = onOpenTraining,
            onOpenSyncQueue = onOpenSyncQueue,
            onOpenSocialRankings = onOpenSocialRankings,
            onOpenSocialFriends = onOpenSocialFriends,
            onOpenWorkoutDetail = onOpenWorkoutDetail
        )
    }
}

@Composable
fun HomeRoute(
    onStartWorkout: (Modality) -> Unit,
    onOpenTraining: () -> Unit,
    onOpenSyncQueue: () -> Unit,
    onOpenSocialRankings: () -> Unit,
    onOpenSocialFriends: () -> Unit,
    onOpenWorkoutDetail: (workoutId: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val currentOnStartWorkout by rememberUpdatedState(onStartWorkout)
    val currentOnOpenTraining by rememberUpdatedState(onOpenTraining)
    val currentOnOpenSyncQueue by rememberUpdatedState(onOpenSyncQueue)
    val currentOnOpenSocialRankings by rememberUpdatedState(onOpenSocialRankings)
    val currentOnOpenSocialFriends by rememberUpdatedState(onOpenSocialFriends)
    val currentOnOpenWorkoutDetail by rememberUpdatedState(onOpenWorkoutDetail)

    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                HomeEffect.NavigateToSyncQueue -> currentOnOpenSyncQueue()
                HomeEffect.NavigateToTraining -> currentOnOpenTraining()
                is HomeEffect.StartWorkout -> currentOnStartWorkout(effect.modality)
                HomeEffect.NavigateToSocialRankings -> currentOnOpenSocialRankings()
                HomeEffect.NavigateToSocialFriends -> currentOnOpenSocialFriends()
                is HomeEffect.NavigateToWorkoutDetail -> currentOnOpenWorkoutDetail(effect.workoutId)
            }
        }
    }

    HomeView(
        uiState = uiState,
        onAction = viewModel::onAction,
        modifier = modifier
    )
}