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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.moviclub.app.core.domain.model.Modality

const val TRAINING_ROUTE = "training"

fun NavGraphBuilder.trainingGraph(
    onStartWorkout: (Modality) -> Unit,
    onOpenWorkoutDetail: (workoutId: String) -> Unit,
    onOpenSensorDiagnostics: () -> Unit
) {
    composable(TRAINING_ROUTE) {
        TrainingRoute(
            onStartWorkout = onStartWorkout,
            onOpenWorkoutDetail = onOpenWorkoutDetail,
            onOpenSensorDiagnostics = onOpenSensorDiagnostics
        )
    }
}

@Composable
fun TrainingRoute(
    onStartWorkout: (Modality) -> Unit,
    onOpenWorkoutDetail: (workoutId: String) -> Unit,
    onOpenSensorDiagnostics: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TrainingViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val currentOnStartWorkout by rememberUpdatedState(onStartWorkout)
    val currentOnOpenWorkoutDetail by rememberUpdatedState(onOpenWorkoutDetail)
    val currentOnOpenSensorDiagnostics by rememberUpdatedState(onOpenSensorDiagnostics)

    // Modalidade aguardando a resposta do diálogo de permissões.
    var pendingModality by rememberSaveable { mutableStateOf<String?>(null) }

    // O treino segue mesmo se o usuário negar (RNF05): sem GPS, grava apenas com acelerômetro/tempo.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        pendingModality?.let { name -> Modality.valueOf(name) }?.let(currentOnStartWorkout)
        pendingModality = null
    }

    LaunchedEffect(viewModel) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is TrainingEffect.StartWorkout -> {
                    val missing = requiredPermissions(effect.modality).filterNot { context.hasPermission(it) }
                    if (missing.isEmpty()) {
                        currentOnStartWorkout(effect.modality)
                    } else {
                        pendingModality = effect.modality.name
                        permissionLauncher.launch(missing.toTypedArray())
                    }
                }
                TrainingEffect.NavigateToSensorDiagnostics -> currentOnOpenSensorDiagnostics()
                is TrainingEffect.NavigateToWorkoutDetail -> currentOnOpenWorkoutDetail(effect.workoutId)
            }
        }
    }

    TrainingView(
        uiState = uiState,
        onAction = viewModel::onAction,
        modifier = modifier
    )
}

private fun requiredPermissions(modality: Modality): List<String> = buildList {
    add(Manifest.permission.ACTIVITY_RECOGNITION)
    if (modality.usesLocation) {
        add(Manifest.permission.ACCESS_FINE_LOCATION)
        add(Manifest.permission.ACCESS_COARSE_LOCATION)
    }
}

private fun Context.hasPermission(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
