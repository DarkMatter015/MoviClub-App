package com.moviclub.app.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.moviclub.app.core.designsystem.components.ActiveWorkoutBanner
import com.moviclub.app.core.hardware.WorkoutSessionManager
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
import com.moviclub.app.features.workout.GymRoutineEditorRoute
import com.moviclub.app.features.workout.WorkoutActiveRoute
import com.moviclub.app.features.workout.WorkoutDetailRoute
import com.moviclub.app.features.workout.WorkoutSummaryRoute
import com.moviclub.app.features.workout.workoutGraph
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WorkoutSessionEntryPoint {
    fun workoutSessionManager(): WorkoutSessionManager
}

@Composable
fun MoviClubApp() {
    val navController = rememberNavController()
    val context = LocalContext.current
    val sessionManager = remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            WorkoutSessionEntryPoint::class.java
        ).workoutSessionManager()
    }
    val activeSession by sessionManager.session.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val isOnActiveWorkoutScreen = backStackEntry?.destination?.hasRoute<WorkoutActiveRoute>() == true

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

    MoviClubAppScaffold(
        navController = navController,
        activeWorkoutBanner = {
            val session = activeSession
            if (session != null && !isOnActiveWorkoutScreen) {
                ActiveWorkoutBanner(
                    session = session,
                    onClick = {
                        navController.navigate(
                            WorkoutActiveRoute(
                                modality = session.modality.name,
                                routineId = session.routineId
                            )
                        ) {
                            launchSingleTop = true
                        }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
    ) { modifier ->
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
                onStartWorkout = { modality ->
                    navController.navigate(WorkoutActiveRoute(modality = modality.name))
                },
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
                onOpenWorkoutDetail = { workoutId ->
                    navController.navigate(WorkoutDetailRoute(workoutId = workoutId))
                }
            )
            trainingGraph(
                onStartWorkout = { modality ->
                    navController.navigate(WorkoutActiveRoute(modality = modality.name))
                },
                onOpenWorkoutDetail = { workoutId ->
                    navController.navigate(WorkoutDetailRoute(workoutId = workoutId))
                },
                onOpenSensorDiagnostics = { navController.navigate(SensorDiagnosticsRoute) },
                onStartRoutineWorkout = { modality, routineId ->
                    navController.navigate(
                        WorkoutActiveRoute(
                            modality = modality.name,
                            routineId = routineId
                        )
                    )
                },
                onOpenRoutineEditor = { routineId ->
                    navController.navigate(GymRoutineEditorRoute(routineId = routineId))
                }
            )
            socialGraph(navController = navController)
            profileGraph(
                navController = navController,
                onNavigateToLogin = navigateToLoginClearingStack,
                onOpenWorkoutDetail = { workoutId ->
                    navController.navigate(WorkoutDetailRoute(workoutId = workoutId))
                }
            )
            workoutGraph(
                navController = navController,
                onNavigateToCreatePost = { workoutId ->
                    navController.navigate(CreatePostRoute(workoutId = workoutId)) {
                        popUpTo<WorkoutSummaryRoute> { inclusive = true }
                    }
                }
            )
        }
    }
}
