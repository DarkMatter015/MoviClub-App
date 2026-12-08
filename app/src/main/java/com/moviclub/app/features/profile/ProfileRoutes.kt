package com.moviclub.app.features.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.moviclub.app.features.profile.about.AboutView
import com.moviclub.app.features.profile.edit.EditProfileEffect
import com.moviclub.app.features.profile.edit.EditProfileView
import com.moviclub.app.features.profile.edit.EditProfileViewModel
import com.moviclub.app.features.profile.preferences.WorkoutPreferencesEffect
import com.moviclub.app.features.profile.preferences.WorkoutPreferencesView
import com.moviclub.app.features.profile.preferences.WorkoutPreferencesViewModel
import com.moviclub.app.features.profile.sensors.SensorDiagnosticsEffect
import com.moviclub.app.features.profile.sensors.SensorDiagnosticsView
import com.moviclub.app.features.profile.sensors.SensorDiagnosticsViewModel
import com.moviclub.app.features.profile.sync.SyncQueueEffect
import com.moviclub.app.features.profile.sync.SyncQueueView
import com.moviclub.app.features.profile.sync.SyncQueueViewModel

const val PROFILE_ROUTE = "profile"
const val EDIT_PROFILE_ROUTE = "edit_profile"
const val WORKOUT_PREFERENCES_ROUTE = "workout_preferences"
const val SENSOR_DIAGNOSTICS_ROUTE = "sensor_diagnostics"
const val SYNC_QUEUE_ROUTE = "sync_queue"
const val ABOUT_ROUTE = "about"

fun NavGraphBuilder.profileGraph(
    onOpenEditProfile: () -> Unit,
    onOpenWorkoutPreferences: () -> Unit,
    onOpenSensorDiagnostics: () -> Unit,
    onOpenSyncQueue: () -> Unit,
    onOpenAbout: () -> Unit,
    onNavigateBack: () -> Unit,
    onNavigateToLogin: () -> Unit
) {
    composable(PROFILE_ROUTE) {
        ProfileRoute(
            onOpenEditProfile = onOpenEditProfile,
            onOpenWorkoutPreferences = onOpenWorkoutPreferences,
            onOpenSensorDiagnostics = onOpenSensorDiagnostics,
            onOpenSyncQueue = onOpenSyncQueue,
            onOpenAbout = onOpenAbout,
            onNavigateToLogin = onNavigateToLogin
        )
    }

    composable(EDIT_PROFILE_ROUTE) {
        EditProfileRoute(onNavigateBack = onNavigateBack)
    }

    composable(WORKOUT_PREFERENCES_ROUTE) {
        WorkoutPreferencesRoute(onNavigateBack = onNavigateBack)
    }

    composable(SENSOR_DIAGNOSTICS_ROUTE) {
        SensorDiagnosticsRoute(onNavigateBack = onNavigateBack)
    }

    composable(SYNC_QUEUE_ROUTE) {
        SyncQueueRoute(onNavigateBack = onNavigateBack)
    }

    composable(ABOUT_ROUTE) {
        AboutView(onNavigateBack = onNavigateBack)
    }
}

@Composable
fun ProfileRoute(
    onOpenEditProfile: () -> Unit,
    onOpenWorkoutPreferences: () -> Unit,
    onOpenSensorDiagnostics: () -> Unit,
    onOpenSyncQueue: () -> Unit,
    onOpenAbout: () -> Unit,
    onNavigateToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val currentOnOpenEditProfile by rememberUpdatedState(onOpenEditProfile)
    val currentOnOpenWorkoutPreferences by rememberUpdatedState(onOpenWorkoutPreferences)
    val currentOnOpenSensorDiagnostics by rememberUpdatedState(onOpenSensorDiagnostics)
    val currentOnOpenSyncQueue by rememberUpdatedState(onOpenSyncQueue)
    val currentOnOpenAbout by rememberUpdatedState(onOpenAbout)
    val currentOnNavigateToLogin by rememberUpdatedState(onNavigateToLogin)

    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                ProfileEffect.NavigateToEditProfile -> currentOnOpenEditProfile()
                ProfileEffect.NavigateToWorkoutPreferences -> currentOnOpenWorkoutPreferences()
                ProfileEffect.NavigateToSensorDiagnostics -> currentOnOpenSensorDiagnostics()
                ProfileEffect.NavigateToSyncQueue -> currentOnOpenSyncQueue()
                ProfileEffect.NavigateToAbout -> currentOnOpenAbout()
                ProfileEffect.NavigateToLogin -> currentOnNavigateToLogin()
            }
        }
    }

    ProfileView(
        uiState = uiState,
        onAction = viewModel::onAction,
        modifier = modifier
    )
}

@Composable
private fun EditProfileRoute(
    onNavigateBack: () -> Unit,
    viewModel: EditProfileViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnNavigateBack by rememberUpdatedState(onNavigateBack)

    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                EditProfileEffect.Saved,
                EditProfileEffect.NavigateBack -> currentOnNavigateBack()
            }
        }
    }

    EditProfileView(uiState = uiState, onAction = viewModel::onAction)
}

@Composable
private fun WorkoutPreferencesRoute(
    onNavigateBack: () -> Unit,
    viewModel: WorkoutPreferencesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnNavigateBack by rememberUpdatedState(onNavigateBack)

    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                WorkoutPreferencesEffect.NavigateBack -> currentOnNavigateBack()
            }
        }
    }

    WorkoutPreferencesView(uiState = uiState, onAction = viewModel::onAction)
}

@Composable
private fun SensorDiagnosticsRoute(
    onNavigateBack: () -> Unit,
    viewModel: SensorDiagnosticsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnNavigateBack by rememberUpdatedState(onNavigateBack)

    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                SensorDiagnosticsEffect.NavigateBack -> currentOnNavigateBack()
            }
        }
    }

    SensorDiagnosticsView(uiState = uiState, onAction = viewModel::onAction)
}

@Composable
private fun SyncQueueRoute(
    onNavigateBack: () -> Unit,
    viewModel: SyncQueueViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnNavigateBack by rememberUpdatedState(onNavigateBack)

    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                SyncQueueEffect.NavigateBack -> currentOnNavigateBack()
            }
        }
    }

    SyncQueueView(uiState = uiState, onAction = viewModel::onAction)
}
