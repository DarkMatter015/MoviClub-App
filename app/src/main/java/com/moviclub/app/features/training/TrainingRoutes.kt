package com.moviclub.app.features.training

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.moviclub.app.core.domain.model.Modality

const val TRAINING_ROUTE = "training"

/**
 * Registra a rota da aba Treinos no grafo de navegação principal.
 */
fun NavGraphBuilder.trainingGraph(
    onStartWorkout: (Modality) -> Unit,
    onOpenWorkoutDetail: (workoutId: String) -> Unit,
    onOpenSensorDiagnostics: () -> Unit,
    onStartRoutineWorkout: (modality: Modality, routineId: String) -> Unit = { modality, _ ->
        onStartWorkout(modality)
    },
    onOpenRoutineEditor: (routineId: String?) -> Unit = {}
) {
    composable(TRAINING_ROUTE) {
        TrainingRoute(
            onStartWorkout = onStartWorkout,
            onOpenWorkoutDetail = onOpenWorkoutDetail,
            onOpenSensorDiagnostics = onOpenSensorDiagnostics,
            onStartRoutineWorkout = onStartRoutineWorkout,
            onOpenRoutineEditor = onOpenRoutineEditor
        )
    }
}

/**
 * Conector da aba Treinos: observa o [TrainingViewModel] e intercepta [TrainingEffect.StartWorkout]
 * para solicitar permissões em runtime (atividade física e localização quando aplicável) antes
 * de navegar para `WorkoutActiveRoute`.
 */
@Composable
fun TrainingRoute(
    onStartWorkout: (Modality) -> Unit,
    onOpenWorkoutDetail: (workoutId: String) -> Unit,
    onOpenSensorDiagnostics: () -> Unit,
    modifier: Modifier = Modifier,
    onStartRoutineWorkout: (modality: Modality, routineId: String) -> Unit = { modality, _ ->
        onStartWorkout(modality)
    },
    onOpenRoutineEditor: (routineId: String?) -> Unit = {},
    viewModel: TrainingViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Mantém referências atualizadas dos callbacks para evitar reiniciar o LaunchedEffect de efeitos.
    val currentOnStartWorkout by rememberUpdatedState(onStartWorkout)
    val currentOnStartRoutineWorkout by rememberUpdatedState(onStartRoutineWorkout)
    val currentOnOpenWorkoutDetail by rememberUpdatedState(onOpenWorkoutDetail)
    val currentOnOpenSensorDiagnostics by rememberUpdatedState(onOpenSensorDiagnostics)
    val currentOnOpenRoutineEditor by rememberUpdatedState(onOpenRoutineEditor)

    // rememberSaveable preserva a intenção de início caso o sistema recrie a Activity durante o diálogo de permissão.
    var pendingModality by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingRoutineId by rememberSaveable { mutableStateOf<String?>(null) }

    val dispatchStart: (Modality, String?) -> Unit = { modality, routineId ->
        if (routineId != null) {
            currentOnStartRoutineWorkout(modality, routineId)
        } else {
            currentOnStartWorkout(modality)
        }
    }

    // O treino segue mesmo se o usuário negar (RNF05): sem GPS, grava apenas com acelerômetro/tempo.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        val modality = pendingModality?.let { name -> Modality.fromNameOrDefault(name) }
        val routineId = pendingRoutineId
        pendingModality = null
        pendingRoutineId = null
        if (modality != null) {
            dispatchStart(modality, routineId)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is TrainingEffect.StartWorkout -> {
                    // Verifica apenas permissões ainda não concedidas para evitar prompts redundantes ao usuário.
                    val missing = requiredPermissions(effect.modality).filterNot { context.hasPermission(it) }
                    if (missing.isEmpty()) {
                        dispatchStart(effect.modality, effect.routineId)
                    } else {
                        pendingModality = effect.modality.name
                        pendingRoutineId = effect.routineId
                        permissionLauncher.launch(missing.toTypedArray())
                    }
                }
                TrainingEffect.NavigateToSensorDiagnostics -> currentOnOpenSensorDiagnostics()
                is TrainingEffect.NavigateToWorkoutDetail -> currentOnOpenWorkoutDetail(effect.workoutId)
                is TrainingEffect.NavigateToGymRoutineEditor -> currentOnOpenRoutineEditor(effect.routineId)
            }
        }
    }

    TrainingView(
        uiState = uiState,
        onAction = viewModel::onAction,
        modifier = modifier
    )
}

/**
 * Define as permissões de runtime necessárias conforme os sensores da modalidade:
 * `ACTIVITY_RECOGNITION` para contagem de passos/intensidade e GPS apenas em modalidades outdoor.
 */
private fun requiredPermissions(modality: Modality): List<String> = buildList {
    add(Manifest.permission.ACTIVITY_RECOGNITION)
    if (modality.usesLocation) {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
    }
}

private fun Context.hasPermission(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
