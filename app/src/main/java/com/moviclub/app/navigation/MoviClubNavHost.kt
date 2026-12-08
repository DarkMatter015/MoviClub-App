package com.moviclub.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.features.auth.LoginRoute
import com.moviclub.app.features.auth.OnboardingRoute
import com.moviclub.app.features.auth.SplashRoute
import com.moviclub.app.features.auth.authGraph
import com.moviclub.app.features.home.homeGraph
import com.moviclub.app.features.profile.SensorDiagnosticsRoute
import com.moviclub.app.features.profile.SyncQueueRoute
import com.moviclub.app.features.profile.profileGraph
import com.moviclub.app.features.social.CreatePostRoute
import com.moviclub.app.features.social.socialGraph
import com.moviclub.app.features.training.trainingGraph
import com.moviclub.app.features.workout.WorkoutActiveView
import kotlinx.coroutines.delay

@Composable
fun MoviClubApp() {
    val navController = rememberNavController()

    val navigateToMainHome: () -> Unit = {
        navController.navigate(BottomNavItem.HOME.route) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
    }

    val navigateToLoginClearingStack: () -> Unit = {
        navController.navigate(LoginRoute) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
    }

    val navigateToOnboardingClearingStack: () -> Unit = {
        navController.navigate(OnboardingRoute) {
            popUpTo(0) { inclusive = true }
            launchSingleTop = true
        }
    }

    MoviClubAppScaffold(navController = navController) { modifier ->
        NavHost(
            navController = navController,
            startDestination = SplashRoute,
            modifier = modifier
        ) {
            authGraph(
                onNavigateToLogin = navigateToLoginClearingStack,
                onNavigateToHome = navigateToMainHome,
                onNavigateToOnboarding = navigateToOnboardingClearingStack
            )
            homeGraph(
                onStartWorkout = { modality -> navController.navigate("workout/${modality.name}") },
                onOpenTraining = {
                    navController.navigate(BottomNavItem.TRAINING.route) {
                        popUpTo(BottomNavItem.HOME.route) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onOpenSyncQueue = { navController.navigate(SyncQueueRoute) },
                onOpenSocialRankings = { navController.navigate("social?tab=rankings") },
                onOpenSocialFriends = { navController.navigate("social?tab=friends") },
                // TODO: navegar para "workout_detail/$workoutId" quando workoutGraph for registrado.
                onOpenWorkoutDetail = { }
            )
            trainingGraph(
                onStartWorkout = { modality -> navController.navigate("workout/${modality.name}") },
                // TODO: navegar para "workout_detail/$workoutId" quando a tela de detalhe for registrada.
                onOpenWorkoutDetail = { },
                onOpenSensorDiagnostics = { navController.navigate(SensorDiagnosticsRoute) }
            )
            socialGraph(navController = navController)
            profileGraph(
                navController = navController,
                onNavigateToLogin = navigateToLoginClearingStack
            )
            composable(
                route = "workout/{modality}",
                arguments = listOf(navArgument("modality") { type = NavType.StringType })
            ) { entry ->
                val modalityName = entry.arguments?.getString("modality")
                val modality = Modality.entries.firstOrNull { it.name == modalityName }
                    ?: error("Unknown workout modality: $modalityName")
                var paused by remember { mutableStateOf(false) }
                var elapsedSeconds by remember { mutableLongStateOf(0L) }
                LaunchedEffect(paused) {
                    while (!paused) {
                        delay(1_000L)
                        elapsedSeconds += 1L
                    }
                }
                WorkoutActiveView(
                    modality = modality,
                    isPaused = paused,
                    onTogglePause = { paused = !paused },
                    onFinish = {
                        navController.navigate(
                            CreatePostRoute(
                                finishedModality = modality.name,
                                finishedDurationSec = elapsedSeconds.coerceAtLeast(60L)
                            )
                        ) {
                            popUpTo("workout/{modality}") { inclusive = true }
                        }
                    }
                )
            }
        }
    }
}
