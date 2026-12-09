package com.moviclub.app.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.moviclub.app.core.designsystem.components.ActiveWorkoutBanner
import com.moviclub.app.core.hardware.WorkoutSessionManager
import com.moviclub.app.core.sync.SocialNotificationNavTarget
import com.moviclub.app.features.auth.LoginRoute
import com.moviclub.app.features.auth.OnboardingRoute
import com.moviclub.app.features.auth.SplashRoute
import com.moviclub.app.features.auth.authGraph
import com.moviclub.app.features.home.homeGraph
import com.moviclub.app.features.profile.SensorDiagnosticsRoute
import com.moviclub.app.features.profile.profileGraph
import com.moviclub.app.features.social.CreateGroupRoute
import com.moviclub.app.features.social.CreatePostRoute
import com.moviclub.app.features.social.SocialChatRoute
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

private val TOP_LEVEL_BASE_ROUTES = setOf(
    BottomNavItem.HOME.route,
    BottomNavItem.TRAINING.route,
    BottomNavItem.SOCIAL.route,
    BottomNavItem.PROFILE.route
)

/**
 * EntryPoint Hilt para obter o [WorkoutSessionManager] singleton dentro da raiz Composable
 * sem acoplá-lo a um ViewModel específico de tela.
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WorkoutSessionEntryPoint {
    fun workoutSessionManager(): WorkoutSessionManager
}

/**
 * Raiz de navegação do MoviClub.
 *
 * Coordena os grafos de autenticação, abas principais e fluxo de treino, além de:
 * - Exibir o [ActiveWorkoutBanner] sempre que houver sessão ativa fora da tela de gravação.
 * - Consumir deep-links de notificações somente após a conclusão da fase de auth/onboarding.
 * - Aplicar transições diferenciadas por categoria de rota (fade-through, eixo Y modal, eixo X).
 */
@Composable
fun MoviClubApp(
    pendingNotificationTarget: SocialNotificationNavTarget? = null,
    onConsumeNotificationTarget: () -> Unit = {}
) {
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
    val currentDestination = backStackEntry?.destination
    val isOnActiveWorkoutScreen = currentDestination?.hasRoute<WorkoutActiveRoute>() == true
    val isOnAuthScreen = currentDestination == null ||
        currentDestination.hasRoute<SplashRoute>() ||
        currentDestination.hasRoute<LoginRoute>() ||
        currentDestination.hasRoute<OnboardingRoute>()

    // Só consome o alvo de notificação depois que o usuário já está em um destino autenticado.
    LaunchedEffect(pendingNotificationTarget, currentDestination) {
        val target = pendingNotificationTarget ?: return@LaunchedEffect
        if (isOnAuthScreen) return@LaunchedEffect

        when (target) {
            is SocialNotificationNavTarget.Chat -> {
                navController.navigate(
                    SocialChatRoute(
                        friendUid = target.friendUid,
                        friendName = target.friendName,
                        friendUsername = target.friendUsername
                    )
                ) {
                    launchSingleTop = true
                }
            }

            // Para abas com query string, launchSingleTop=false garante atualização do argumento `tab`.
            SocialNotificationNavTarget.Feed -> {
                navController.navigate("social?tab=feed") {
                    popUpTo(BottomNavItem.HOME.route) {
                        inclusive = false
                        saveState = false
                    }
                    launchSingleTop = false
                    restoreState = false
                }
            }

            SocialNotificationNavTarget.Friends -> {
                navController.navigate("social?tab=friends") {
                    popUpTo(BottomNavItem.HOME.route) {
                        inclusive = false
                        saveState = false
                    }
                    launchSingleTop = false
                    restoreState = false
                }
            }
        }
        onConsumeNotificationTarget()
    }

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

    // Navegação padronizada para abas raiz com pilha plana ancorada em HOME (sem saveState/restoreState).
    val navigateToTopLevelTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(BottomNavItem.HOME.route) {
                inclusive = false
                saveState = false
            }
            launchSingleTop = true
            restoreState = false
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
            modifier = modifier,
            enterTransition = { moviClubEnterTransition() },
            exitTransition = { moviClubExitTransition() },
            popEnterTransition = { moviClubPopEnterTransition() },
            popExitTransition = { moviClubPopExitTransition() }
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
                onOpenTraining = { navigateToTopLevelTab(BottomNavItem.TRAINING.route) },
                onOpenSocialRankings = { navigateToTopLevelTab("social?tab=rankings") },
                onOpenSocialFriends = { navigateToTopLevelTab("social?tab=friends") },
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
                onNavigateToLogin = navigateToLoginClearingStack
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

private fun NavDestination.isTopLevelRoute(): Boolean =
    route?.substringBefore("?") in TOP_LEVEL_BASE_ROUTES

// Destinos de foco/criação que sobem verticalmente sobre o fluxo atual (eixo Y).
private fun NavDestination.isModalFocusRoute(): Boolean =
    hasRoute<WorkoutActiveRoute>() ||
        hasRoute<WorkoutSummaryRoute>() ||
        hasRoute<CreatePostRoute>() ||
        hasRoute<CreateGroupRoute>()

private fun NavDestination.isSplashRoute(): Boolean =
    hasRoute<SplashRoute>()

// Seleciona o padrão de transição Material conforme a hierarquia entre origem e destino:
// Splash e trocas entre abas usam fade-through; modais usam eixo Y; demais drill-downs usam eixo X.
private fun AnimatedContentTransitionScope<NavBackStackEntry>.moviClubEnterTransition(): EnterTransition =
    when {
        initialState.destination.isSplashRoute() ||
            targetState.destination.isSplashRoute() ||
            (initialState.destination.isTopLevelRoute() && targetState.destination.isTopLevelRoute()) ->
            fadeThroughEnter()

        targetState.destination.isModalFocusRoute() ->
            sharedAxisYEnter()

        else ->
            sharedAxisXEnter()
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.moviClubExitTransition(): ExitTransition =
    when {
        initialState.destination.isSplashRoute() ||
            targetState.destination.isSplashRoute() ||
            (initialState.destination.isTopLevelRoute() && targetState.destination.isTopLevelRoute()) ->
            fadeThroughExit()

        targetState.destination.isModalFocusRoute() ->
            fadeOut(animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing))

        else ->
            sharedAxisXExit()
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.moviClubPopEnterTransition(): EnterTransition =
    when {
        initialState.destination.isTopLevelRoute() && targetState.destination.isTopLevelRoute() ->
            fadeThroughEnter()

        initialState.destination.isModalFocusRoute() ->
            fadeIn(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing))

        else ->
            sharedAxisXPopEnter()
    }

private fun AnimatedContentTransitionScope<NavBackStackEntry>.moviClubPopExitTransition(): ExitTransition =
    when {
        initialState.destination.isTopLevelRoute() && targetState.destination.isTopLevelRoute() ->
            fadeThroughExit()

        initialState.destination.isModalFocusRoute() ->
            sharedAxisYPopExit()

        else ->
            sharedAxisXPopExit()
    }

private fun fadeThroughEnter(): EnterTransition =
    fadeIn(
        animationSpec = tween(
            durationMillis = 220,
            delayMillis = 90,
            easing = FastOutSlowInEasing
        )
    ) + scaleIn(
        initialScale = 0.98f,
        animationSpec = tween(
            durationMillis = 220,
            delayMillis = 90,
            easing = FastOutSlowInEasing
        )
    )

private fun fadeThroughExit(): ExitTransition =
    fadeOut(animationSpec = tween(durationMillis = 90, easing = FastOutSlowInEasing))

private fun sharedAxisXEnter(): EnterTransition =
    slideInHorizontally(
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        initialOffsetX = { fullWidth -> fullWidth / 5 }
    ) + fadeIn(animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing))

private fun sharedAxisXExit(): ExitTransition =
    slideOutHorizontally(
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        targetOffsetX = { fullWidth -> -fullWidth / 6 }
    ) + fadeOut(animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing))

private fun sharedAxisXPopEnter(): EnterTransition =
    slideInHorizontally(
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        initialOffsetX = { fullWidth -> -fullWidth / 6 }
    ) + fadeIn(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing))

private fun sharedAxisXPopExit(): ExitTransition =
    slideOutHorizontally(
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        targetOffsetX = { fullWidth -> fullWidth / 5 }
    ) + fadeOut(animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing))

private fun sharedAxisYEnter(): EnterTransition =
    slideInVertically(
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        initialOffsetY = { fullHeight -> fullHeight / 6 }
    ) + fadeIn(animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing))

private fun sharedAxisYPopExit(): ExitTransition =
    slideOutVertically(
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        targetOffsetY = { fullHeight -> fullHeight / 6 }
    ) + fadeOut(animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing))
