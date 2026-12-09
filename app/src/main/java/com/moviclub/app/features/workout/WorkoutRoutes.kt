package com.moviclub.app.features.workout

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.hardware.service.WorkoutTrackingService
import com.moviclub.app.features.workout.active.WorkoutActiveAction
import com.moviclub.app.features.workout.active.WorkoutActiveEffect
import com.moviclub.app.features.workout.active.WorkoutActiveView
import com.moviclub.app.features.workout.active.WorkoutActiveViewModel
import com.moviclub.app.features.workout.detail.WorkoutDetailEffect
import com.moviclub.app.features.workout.detail.WorkoutDetailView
import com.moviclub.app.features.workout.detail.WorkoutDetailViewModel
import com.moviclub.app.features.workout.routine.GymRoutineEditorEffect
import com.moviclub.app.features.workout.routine.GymRoutineEditorView
import com.moviclub.app.features.workout.routine.GymRoutineEditorViewModel
import com.moviclub.app.features.workout.summary.WorkoutSummaryAction
import com.moviclub.app.features.workout.summary.WorkoutSummaryEffect
import com.moviclub.app.features.workout.summary.WorkoutSummaryView
import com.moviclub.app.features.workout.summary.WorkoutSummaryViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** Rota tipada para a sessão de treino em andamento; `routineId` é opcional (apenas Academia). */
@Serializable
data class WorkoutActiveRoute(
    val modality: String,
    val routineId: String? = null
)

/** Rota tipada do editor de fichas de academia (`routineId == null` cria nova ficha). */
@Serializable
data class GymRoutineEditorRoute(
    val routineId: String? = null
)

/** Rota tipada do resumo pós-treino após finalização bem-sucedida. */
@Serializable
data class WorkoutSummaryRoute(
    val workoutId: String
)

/** Rota tipada de visualização detalhada de um treino salvo no histórico. */
@Serializable
data class WorkoutDetailRoute(
    val workoutId: String
)

/**
 * Registra todas as telas do fluxo de treino (`WorkoutActiveRoute`, `GymRoutineEditorRoute`,
 * `WorkoutSummaryRoute` e `WorkoutDetailRoute`) no grafo de navegação.
 */
fun NavGraphBuilder.workoutGraph(
    navController: NavHostController,
    onNavigateToCreatePost: (workoutId: String) -> Unit
) {
    composable<WorkoutActiveRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<WorkoutActiveRoute>()
        WorkoutActiveScreenRoute(
            modality = Modality.fromNameOrDefault(route.modality),
            routineId = route.routineId,
            onMinimize = { navController.popBackStack() },
            onFinished = { workoutId ->
                // Remove WorkoutActiveRoute da pilha para impedir que o usuário retorne a uma sessão já encerrada.
                navController.navigate(WorkoutSummaryRoute(workoutId = workoutId)) {
                    popUpTo<WorkoutActiveRoute> { inclusive = true }
                }
            },
            onDiscarded = { navController.popBackStack() }
        )
    }

    composable<GymRoutineEditorRoute> {
        GymRoutineEditorScreenRoute(
            onSaved = { navController.popBackStack() },
            onNavigateBack = { navController.popBackStack() }
        )
    }

    composable<WorkoutSummaryRoute> {
        WorkoutSummaryScreenRoute(
            onNavigateToCreatePost = onNavigateToCreatePost,
            onDone = { navController.popBackStack() }
        )
    }

    composable<WorkoutDetailRoute> {
        WorkoutDetailScreenRoute(
            onNavigateBack = { navController.popBackStack() }
        )
    }
}

/**
 * Conector da tela de treino ativo.
 *
 * Responsável por solicitar permissões pendentes (incluindo `POST_NOTIFICATIONS` no Android 13+
 * para a notificação persistente do foreground service), iniciar/atualizar o
 * [WorkoutTrackingService] e coordenar efeitos de minimizar, descartar ou finalizar o treino.
 */
@Composable
private fun WorkoutActiveScreenRoute(
    modality: Modality,
    routineId: String?,
    onMinimize: () -> Unit,
    onFinished: (workoutId: String) -> Unit,
    onDiscarded: () -> Unit,
    viewModel: WorkoutActiveViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val currentOnMinimize by rememberUpdatedState(onMinimize)
    val currentOnFinished by rememberUpdatedState(onFinished)
    val currentOnDiscarded by rememberUpdatedState(onDiscarded)

    // Garante que o prompt de permissão dispare no máximo uma vez por instância/sessão aberta.
    var requestedPermissions by rememberSaveable(modality, routineId) { mutableStateOf(false) }

    // Inicia ou reanexa a sessão no gerenciador e sobe o foreground service para manter sensores em segundo plano.
    val startOrRefreshSession: () -> Unit = {
        val hasLocation = context.hasLocationPermission()
        val hasActivity = context.hasPermission(Manifest.permission.ACTIVITY_RECOGNITION)
        viewModel.ensureSessionStarted(
            hasLocationPermission = hasLocation,
            hasActivityPermission = hasActivity
        )
        viewModel.refreshTrackingPermissions(
            hasLocationPermission = hasLocation,
            hasActivityPermission = hasActivity
        )
        WorkoutTrackingService.start(context)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        startOrRefreshSession()
    }

    LaunchedEffect(modality, routineId) {
        val missing = requiredPermissionsFor(modality).filterNot { context.hasPermission(it) }
        if (missing.isNotEmpty() && !requestedPermissions) {
            requestedPermissions = true
            permissionLauncher.launch(missing.toTypedArray())
        } else {
            startOrRefreshSession()
        }
    }

    // O botão Voltar do sistema apenas minimiza a tela mantendo a sessão e o serviço ativos.
    BackHandler {
        viewModel.onAction(WorkoutActiveAction.Minimize)
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                WorkoutActiveEffect.Minimized -> currentOnMinimize()
                is WorkoutActiveEffect.Finished -> {
                    // Encerra o foreground service somente quando a sessão termina ou é descartada.
                    WorkoutTrackingService.stop(context)
                    currentOnFinished(effect.workoutId)
                }

                WorkoutActiveEffect.Discarded -> {
                    WorkoutTrackingService.stop(context)
                    currentOnDiscarded()
                }

                is WorkoutActiveEffect.ShowMessage -> launch {
                    snackbarHostState.showSnackbar(effect.message)
                }
            }
        }
    }

    WorkoutActiveView(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction
    )
}

@Composable
private fun GymRoutineEditorScreenRoute(
    onSaved: () -> Unit,
    onNavigateBack: () -> Unit,
    viewModel: GymRoutineEditorViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val currentOnSaved by rememberUpdatedState(onSaved)

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                GymRoutineEditorEffect.RoutineSaved -> currentOnSaved()
                is GymRoutineEditorEffect.ShowMessage -> launch {
                    snackbarHostState.showSnackbar(effect.message)
                }
            }
        }
    }

    GymRoutineEditorView(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction,
        onNavigateBack = onNavigateBack
    )
}

@Composable
private fun WorkoutSummaryScreenRoute(
    onNavigateToCreatePost: (workoutId: String) -> Unit,
    onDone: () -> Unit,
    viewModel: WorkoutSummaryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val currentOnNavigateToCreatePost by rememberUpdatedState(onNavigateToCreatePost)
    val currentOnDone by rememberUpdatedState(onDone)

    // Intercepta o Voltar do sistema para garantir persistência da descrição e enfileiramento de sync.
    BackHandler {
        viewModel.onAction(WorkoutSummaryAction.ConfirmDone)
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is WorkoutSummaryEffect.NavigateToCreatePost -> {
                    currentOnNavigateToCreatePost(effect.workoutId)
                }

                WorkoutSummaryEffect.NavigateBack -> currentOnDone()
                is WorkoutSummaryEffect.ShowMessage -> launch {
                    snackbarHostState.showSnackbar(effect.message)
                }
            }
        }
    }

    WorkoutSummaryView(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction
    )
}

@Composable
private fun WorkoutDetailScreenRoute(
    onNavigateBack: () -> Unit,
    viewModel: WorkoutDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val currentOnNavigateBack by rememberUpdatedState(onNavigateBack)

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                WorkoutDetailEffect.WorkoutDeleted -> currentOnNavigateBack()
                is WorkoutDetailEffect.ShowMessage -> launch {
                    snackbarHostState.showSnackbar(effect.message)
                }
            }
        }
    }

    WorkoutDetailView(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction,
        onNavigateBack = currentOnNavigateBack
    )
}

/**
 * Permissões solicitadas na entrada de [WorkoutActiveScreenRoute]: sensores de movimento/GPS
 * para modalidades outdoor e notificação para o foreground service no Android 13+.
 */
private fun requiredPermissionsFor(modality: Modality): List<String> = buildList {
    if (modality.usesLocation) {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
        add(Manifest.permission.ACTIVITY_RECOGNITION)
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.POST_NOTIFICATIONS)
    }
}

private fun Context.hasLocationPermission(): Boolean =
    hasPermission(Manifest.permission.ACCESS_FINE_LOCATION) ||
        hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)

private fun Context.hasPermission(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
