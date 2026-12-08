package com.moviclub.app.features.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.moviclub.app.core.domain.model.Modality

@Composable
fun HomeRoute(
    onStartWorkout: (Modality) -> Unit,
    onOpenTraining: () -> Unit,
    onOpenSyncQueue: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    HomeView(
        uiState = uiState,
        onStartWorkout = onStartWorkout,
        onOpenTraining = onOpenTraining,
        onOpenSyncQueue = onOpenSyncQueue,
        modifier = modifier
    )
}
