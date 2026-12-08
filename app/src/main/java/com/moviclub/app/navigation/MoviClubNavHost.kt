package com.moviclub.app.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.moviclub.app.features.home.HomeRoute
import com.moviclub.app.features.profile.ABOUT_ROUTE
import com.moviclub.app.features.profile.EDIT_PROFILE_ROUTE
import com.moviclub.app.features.profile.SENSOR_DIAGNOSTICS_ROUTE
import com.moviclub.app.features.profile.SYNC_QUEUE_ROUTE
import com.moviclub.app.features.profile.WORKOUT_PREFERENCES_ROUTE
import com.moviclub.app.features.profile.profileGraph
import com.moviclub.app.features.social.SocialView
import com.moviclub.app.features.training.trainingGraph
import com.moviclub.app.features.workout.WorkoutActiveView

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
            composable(BottomNavItem.HOME.route) {
                HomeRoute(
                    onStartWorkout = { modality -> navController.navigate("workout/${modality.name}") },
                    onOpenTraining = { navController.navigate(BottomNavItem.TRAINING.route) }
                )
            }
            trainingGraph(
                onStartWorkout = { modality -> navController.navigate("workout/${modality.name}") },
                // TODO: navegar para "workout_detail/$workoutId" quando a tela de detalhe for registrada.
                onOpenWorkoutDetail = { },
                onOpenSensorDiagnostics = { navController.navigate(SENSOR_DIAGNOSTICS_ROUTE) }
            )
            composable(BottomNavItem.SOCIAL.route) { SocialView() }
            profileGraph(
                onOpenEditProfile = { navController.navigate(EDIT_PROFILE_ROUTE) },
                onOpenWorkoutPreferences = { navController.navigate(WORKOUT_PREFERENCES_ROUTE) },
                onOpenSensorDiagnostics = { navController.navigate(SENSOR_DIAGNOSTICS_ROUTE) },
                onOpenSyncQueue = { navController.navigate(SYNC_QUEUE_ROUTE) },
                onOpenAbout = { navController.navigate(ABOUT_ROUTE) },
                onNavigateBack = { navController.popBackStack() },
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
                WorkoutActiveView(
                    modality = modality,
                    isPaused = paused,
                    onTogglePause = { paused = !paused },
                    onFinish = { navController.popBackStack() }
                )
            }
        }
    }
}
