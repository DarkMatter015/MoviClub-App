package com.moviclub.app.features.workout.detail

import androidx.compose.runtime.Immutable
import com.moviclub.app.core.domain.model.Workout
import com.moviclub.app.core.util.LatLngPoint

/** Estado da tela de detalhe de treino, incluindo diálogos de edição/exclusão offline. */
@Immutable
data class WorkoutDetailUiState(
    val isLoading: Boolean = true,
    val workout: Workout? = null,
    val routePoints: List<LatLngPoint> = emptyList(),
    val showEditDescriptionDialog: Boolean = false,
    val editDescriptionDraft: String = "",
    val showDeleteDialog: Boolean = false,
    val isProcessing: Boolean = false
)

/** Ações do detalhe de treino: edição de descrição, exclusão local e reenvio de sincronização. */
sealed interface WorkoutDetailAction {
    data object OpenEditDescriptionDialog : WorkoutDetailAction
    data class UpdateDescriptionDraft(val text: String) : WorkoutDetailAction
    data object DismissEditDescriptionDialog : WorkoutDetailAction
    data object ConfirmEditDescription : WorkoutDetailAction
    data object OpenDeleteDialog : WorkoutDetailAction
    data object DismissDeleteDialog : WorkoutDetailAction
    data object ConfirmDeleteWorkout : WorkoutDetailAction
    data object RetrySync : WorkoutDetailAction
}

/** Efeitos únicos de retorno após exclusão ou mensagens de feedback de sincronização/edição. */
sealed interface WorkoutDetailEffect {
    data object WorkoutDeleted : WorkoutDetailEffect
    data class ShowMessage(val message: String) : WorkoutDetailEffect
}
