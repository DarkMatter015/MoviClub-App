package com.moviclub.app.features.workout.detail

import androidx.compose.runtime.Immutable
import com.moviclub.app.core.domain.model.Workout
import com.moviclub.app.core.util.LatLngPoint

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

sealed interface WorkoutDetailEffect {
    data object WorkoutDeleted : WorkoutDetailEffect
    data class ShowMessage(val message: String) : WorkoutDetailEffect
}
