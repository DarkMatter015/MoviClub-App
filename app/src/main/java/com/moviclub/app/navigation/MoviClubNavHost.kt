package com.moviclub.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.moviclub.app.features.home.HomeView
import com.moviclub.app.features.profile.ProfileView
import com.moviclub.app.features.social.SocialView
import com.moviclub.app.features.training.TrainingView
import com.moviclub.app.features.workout.WorkoutActiveView
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.tracking.TrackingService

@Composable
fun MoviClubApp() {
    val navController = rememberNavController()
    MoviClubAppScaffold(navController = navController) { modifier ->
        NavHost(navController = navController, startDestination = BottomNavItem.HOME.route, modifier = modifier) {
            composable(BottomNavItem.HOME.route) {
                HomeView(
                    onStartWorkout = { modality -> navController.navigate("workout/${modality.name}") },
                    onOpenTraining = { navController.navigate(BottomNavItem.TRAINING.route) }
                )
            }
            composable(BottomNavItem.TRAINING.route) {
                TrainingView(onStartWorkout = { modality -> navController.navigate("workout/${modality.name}") })
            }
            composable(BottomNavItem.SOCIAL.route) { SocialView() }
            composable(BottomNavItem.PROFILE.route) { ProfileView() }
            composable(
                route = "workout/{modality}",
                arguments = listOf(navArgument("modality") { type = NavType.StringType })
            ) { entry ->
                val modalityName = entry.arguments?.getString("modality")
                val modality = Modality.values().firstOrNull { it.name == modalityName }
                    ?: error("Unknown workout modality: $modalityName")
                val context = LocalContext.current
                val state by TrackingService.state.collectAsState()
                val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
                    if (it[Manifest.permission.ACTIVITY_RECOGNITION] == true && it[Manifest.permission.ACCESS_FINE_LOCATION] == true)
                        TrackingService.start(context, modality)
                    else navController.popBackStack()
                }
                LaunchedEffect(Unit) {
                    permissions.launch(
                        arrayOf(Manifest.permission.ACTIVITY_RECOGNITION, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.POST_NOTIFICATIONS)
                    )
                }
                var paused by remember { mutableStateOf(false) }
                WorkoutActiveView(
                    modality = modality,
                    state = state,
                    isPaused = paused,
                    onExercisesChange = { TrackingService.setExercises(it) },
                    onTogglePause = { TrackingService.send(context, TrackingService.ACTION_PAUSE) },
                    onFinish = {
                        TrackingService.send(context, TrackingService.ACTION_STOP)
                        navController.popBackStack()
                    }
                )
            }
        }
    }
}
