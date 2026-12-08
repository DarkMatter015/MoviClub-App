package com.moviclub.app.features.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.moviclub.app.core.hardware.sensor.SensorDiagnosticsMonitor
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

const val RESULT_DISPLAY_NAME = "profile_display_name"
const val RESULT_USERNAME = "profile_username"

fun NavGraphBuilder.profileGraph(
    onOpenEditProfile: () -> Unit,
    onOpenWorkoutPreferences: () -> Unit,
    onOpenSensorDiagnostics: () -> Unit,
    onOpenSyncQueue: () -> Unit,
    onOpenAbout: () -> Unit,
    onNavigateBack: () -> Unit,
    onProfileSaved: (displayName: String, username: String) -> Unit,
    onLoggedOut: () -> Unit
) {
    composable(PROFILE_ROUTE) { backStackEntry ->
        val updatedName by backStackEntry.savedStateHandle
            .getStateFlow<String?>(RESULT_DISPLAY_NAME, null)
            .collectAsStateWithLifecycle()
        val updatedUsername by backStackEntry.savedStateHandle
            .getStateFlow<String?>(RESULT_USERNAME, null)
            .collectAsStateWithLifecycle()

        ProfileRoute(
            updatedDisplayName = updatedName,
            updatedUsername = updatedUsername,
            onIdentityConsumed = {
                backStackEntry.savedStateHandle.remove<String>(RESULT_DISPLAY_NAME)
                backStackEntry.savedStateHandle.remove<String>(RESULT_USERNAME)
            },
            onOpenEditProfile = onOpenEditProfile,
            onOpenWorkoutPreferences = onOpenWorkoutPreferences,
            onOpenSensorDiagnostics = onOpenSensorDiagnostics,
            onOpenSyncQueue = onOpenSyncQueue,
            onOpenAbout = onOpenAbout,
            onLoggedOut = onLoggedOut
        )
    }

    composable(EDIT_PROFILE_ROUTE) {
        EditProfileRoute(
            onSaved = onProfileSaved,
            onNavigateBack = onNavigateBack
        )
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
    onLoggedOut: () -> Unit,
    modifier: Modifier = Modifier,
    updatedDisplayName: String? = null,
    updatedUsername: String? = null,
    onIdentityConsumed: () -> Unit = {},
    viewModel: ProfileViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val currentOnOpenEditProfile by rememberUpdatedState(onOpenEditProfile)
    val currentOnOpenWorkoutPreferences by rememberUpdatedState(onOpenWorkoutPreferences)
    val currentOnOpenSensorDiagnostics by rememberUpdatedState(onOpenSensorDiagnostics)
    val currentOnOpenSyncQueue by rememberUpdatedState(onOpenSyncQueue)
    val currentOnOpenAbout by rememberUpdatedState(onOpenAbout)
    val currentOnLoggedOut by rememberUpdatedState(onLoggedOut)
    val currentOnIdentityConsumed by rememberUpdatedState(onIdentityConsumed)

    LaunchedEffect(updatedDisplayName, updatedUsername) {
        if (updatedDisplayName != null && updatedUsername != null) {
            viewModel.updateIdentity(updatedDisplayName, updatedUsername)
            currentOnIdentityConsumed()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                ProfileEffect.NavigateToEditProfile -> currentOnOpenEditProfile()
                ProfileEffect.NavigateToWorkoutPreferences -> currentOnOpenWorkoutPreferences()
                ProfileEffect.NavigateToSensorDiagnostics -> currentOnOpenSensorDiagnostics()
                ProfileEffect.NavigateToSyncQueue -> currentOnOpenSyncQueue()
                ProfileEffect.NavigateToAbout -> currentOnOpenAbout()
                ProfileEffect.PerformLogout -> currentOnLoggedOut()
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
    onSaved: (displayName: String, username: String) -> Unit,
    onNavigateBack: () -> Unit,
    viewModel: EditProfileViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnSaved by rememberUpdatedState(onSaved)
    val currentOnNavigateBack by rememberUpdatedState(onNavigateBack)

    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is EditProfileEffect.Saved -> currentOnSaved(effect.displayName, effect.username)
                EditProfileEffect.NavigateBack -> currentOnNavigateBack()
            }
        }
    }

    EditProfileView(uiState = uiState, onAction = viewModel::onAction)
}

@Composable
private fun WorkoutPreferencesRoute(
    onNavigateBack: () -> Unit,
    viewModel: WorkoutPreferencesViewModel = viewModel()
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
    onNavigateBack: () -> Unit
) {
    val appContext = LocalContext.current.applicationContext
    val factory = remember(appContext) {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val monitor = SensorDiagnosticsMonitor(appContext)
                return SensorDiagnosticsViewModel(sensorStreamFactory = monitor::observe) as T
            }
        }
    }
    val viewModel: SensorDiagnosticsViewModel = viewModel(factory = factory)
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
    viewModel: SyncQueueViewModel = viewModel()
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
