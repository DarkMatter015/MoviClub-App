package com.moviclub.app.features.profile

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.moviclub.app.BuildConfig
import com.moviclub.app.features.profile.about.AboutView
import com.moviclub.app.features.profile.edit.EditProfileEffect
import com.moviclub.app.features.profile.edit.EditProfileView
import com.moviclub.app.features.profile.edit.EditProfileViewModel
import com.moviclub.app.features.profile.preferences.WorkoutPreferencesEffect
import com.moviclub.app.features.profile.preferences.WorkoutPreferencesView
import com.moviclub.app.features.profile.preferences.WorkoutPreferencesViewModel
import com.moviclub.app.features.profile.sensors.SensorDiagnosticsAction
import com.moviclub.app.features.profile.sensors.SensorDiagnosticsView
import com.moviclub.app.features.profile.sensors.SensorDiagnosticsViewModel
import com.moviclub.app.features.profile.sync.SyncQueueEffect
import com.moviclub.app.features.profile.sync.SyncQueueView
import com.moviclub.app.features.profile.sync.SyncQueueViewModel
import com.moviclub.app.navigation.BottomNavItem
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object EditProfileRoute

@Serializable
data object WorkoutPreferencesRoute

@Serializable
data object SensorDiagnosticsRoute

@Serializable
data object SyncQueueRoute

@Serializable
data object AboutRoute

fun NavGraphBuilder.profileGraph(
    navController: NavHostController,
    onNavigateToLogin: () -> Unit,
    onOpenWorkoutDetail: ((workoutId: String) -> Unit)? = null
) {
    composable(BottomNavItem.PROFILE.route) {
        ProfileRoute(
            onNavigateToEditProfile = { navController.navigate(EditProfileRoute) },
            onNavigateToWorkoutPreferences = { navController.navigate(WorkoutPreferencesRoute) },
            onNavigateToSensorDiagnostics = { navController.navigate(SensorDiagnosticsRoute) },
            onNavigateToSyncQueue = { navController.navigate(SyncQueueRoute) },
            onNavigateToAbout = { navController.navigate(AboutRoute) },
            onNavigateToLogin = onNavigateToLogin
        )
    }

    composable<EditProfileRoute> {
        EditProfileScreenRoute(
            onNavigateBack = { navController.popBackStack() }
        )
    }

    composable<WorkoutPreferencesRoute> {
        WorkoutPreferencesScreenRoute(
            onNavigateBack = { navController.popBackStack() }
        )
    }

    composable<SensorDiagnosticsRoute> {
        SensorDiagnosticsScreenRoute(
            onNavigateBack = { navController.popBackStack() }
        )
    }

    composable<SyncQueueRoute> {
        SyncQueueScreenRoute(
            onNavigateBack = { navController.popBackStack() },
            onOpenWorkoutDetail = onOpenWorkoutDetail
        )
    }

    composable<AboutRoute> {
        AboutView(
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            onNavigateBack = { navController.popBackStack() }
        )
    }
}

@Composable
fun ProfileRoute(
    onNavigateToEditProfile: () -> Unit,
    onNavigateToWorkoutPreferences: () -> Unit,
    onNavigateToSensorDiagnostics: () -> Unit,
    onNavigateToSyncQueue: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onNavigateToLogin: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var pendingNotificationAction by remember { mutableStateOf<ProfileAction?>(null) }
    val supportsLiveUpdates = Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA
    var isLiveUpdatesEnabled by remember {
        mutableStateOf(context.canPostPromotedLiveUpdates())
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isLiveUpdatesEnabled = context.canPostPromotedLiveUpdates()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val actionToDispatch = pendingNotificationAction
        pendingNotificationAction = null
        if (granted && actionToDispatch != null) {
            viewModel.onAction(actionToDispatch)
        } else if (!granted) {
            viewModel.onAction(ProfileAction.NotificationPermissionDenied)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                ProfileEffect.NavigateToEditProfile -> onNavigateToEditProfile()
                ProfileEffect.NavigateToWorkoutPreferences -> onNavigateToWorkoutPreferences()
                ProfileEffect.NavigateToSensorDiagnostics -> onNavigateToSensorDiagnostics()
                ProfileEffect.NavigateToSyncQueue -> onNavigateToSyncQueue()
                ProfileEffect.NavigateToAbout -> onNavigateToAbout()
                ProfileEffect.NavigateToLogin -> onNavigateToLogin()
                is ProfileEffect.ShowMessage -> launch {
                    snackbarHostState.showSnackbar(effect.message)
                }
            }
        }
    }

    val handleAction: (ProfileAction) -> Unit = { action ->
        val needsNotificationPermission =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ((action is ProfileAction.ToggleStreakReminder && action.enabled) ||
                    (action is ProfileAction.ToggleRankingAlerts && action.enabled) ||
                    (action is ProfileAction.ToggleSocialAlerts && action.enabled) ||
                    action is ProfileAction.ConfirmReminderTime) &&
                !context.isPermissionGranted(Manifest.permission.POST_NOTIFICATIONS)

        if (needsNotificationPermission) {
            pendingNotificationAction = action
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.onAction(action)
        }
    }

    ProfileView(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onAction = handleAction,
        showLiveUpdatesOption = supportsLiveUpdates,
        isLiveUpdatesEnabled = isLiveUpdatesEnabled,
        onOpenLiveUpdatesSettings = { context.openLiveUpdatesSettings() },
        modifier = modifier
    )
}

@Composable
private fun EditProfileScreenRoute(
    onNavigateBack: () -> Unit,
    viewModel: EditProfileViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                EditProfileEffect.ProfileSaved -> onNavigateBack()
                is EditProfileEffect.ShowMessage -> launch {
                    snackbarHostState.showSnackbar(effect.message)
                }
            }
        }
    }

    EditProfileView(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack
    )
}

@Composable
private fun WorkoutPreferencesScreenRoute(
    onNavigateBack: () -> Unit,
    viewModel: WorkoutPreferencesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is WorkoutPreferencesEffect.ShowMessage -> launch {
                    snackbarHostState.showSnackbar(effect.message)
                }
            }
        }
    }

    WorkoutPreferencesView(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack
    )
}

@Composable
private fun SensorDiagnosticsScreenRoute(
    onNavigateBack: () -> Unit,
    viewModel: SensorDiagnosticsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun refreshPermissions() {
        val hasActivity = context.isPermissionGranted(Manifest.permission.ACTIVITY_RECOGNITION)
        val hasLocation = context.isPermissionGranted(Manifest.permission.ACCESS_FINE_LOCATION) ||
            context.isPermissionGranted(Manifest.permission.ACCESS_COARSE_LOCATION)
        viewModel.onAction(
            SensorDiagnosticsAction.PermissionsUpdated(
                hasActivityRecognition = hasActivity,
                hasLocation = hasLocation
            )
        )
    }

    val activityPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { refreshPermissions() }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { refreshPermissions() }

    DisposableEffect(lifecycleOwner) {
        refreshPermissions()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    SensorDiagnosticsView(
        uiState = uiState,
        onAction = viewModel::onAction,
        onRequestActivityPermission = {
            activityPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
        },
        onRequestLocationPermission = {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        },
        onOpenLocationSettings = {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
        },
        onNavigateBack = onNavigateBack
    )
}

@Composable
private fun SyncQueueScreenRoute(
    onNavigateBack: () -> Unit,
    onOpenWorkoutDetail: ((workoutId: String) -> Unit)? = null,
    viewModel: SyncQueueViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SyncQueueEffect.NavigateToWorkoutDetail -> {
                    if (onOpenWorkoutDetail != null) {
                        onOpenWorkoutDetail(effect.workoutId)
                    } else {
                        launch {
                            snackbarHostState.showSnackbar(
                                "A tela de detalhe do treino será habilitada assim que o fluxo de treino for integrado."
                            )
                        }
                    }
                }
                is SyncQueueEffect.ShowMessage -> launch {
                    snackbarHostState.showSnackbar(effect.message)
                }
            }
        }
    }

    SyncQueueView(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack
    )
}

private fun Context.isPermissionGranted(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

private fun Context.canPostPromotedLiveUpdates(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return false
    val manager = getSystemService(NotificationManager::class.java) ?: return false
    return runCatching { manager.canPostPromotedNotifications() }.getOrDefault(false)
}

private fun Context.openLiveUpdatesSettings() {
    val liveIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
        Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        }
    } else {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        }
    }
    runCatching { startActivity(liveIntent) }.onFailure {
        runCatching {
            startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                }
            )
        }.onFailure {
            runCatching {
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", packageName, null)
                    }
                )
            }
        }
    }
}
