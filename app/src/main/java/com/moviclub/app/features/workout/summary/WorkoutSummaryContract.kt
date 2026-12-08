package com.moviclub.app.features.workout.summary

import androidx.compose.runtime.Immutable
import com.moviclub.app.core.domain.model.Workout
import com.moviclub.app.core.util.LatLngPoint

@Immutable
data class WorkoutSummaryUiState(
    val isLoading: Boolean = true,
    val workout: Workout? = null,
    val routePoints: List<LatLngPoint> = emptyList(),
    val description: String = "",
    val isOnline: Boolean = true,
    val isSubmitting: Boolean = false
) {
    companion object {
        const val MAX_DESCRIPTION_LENGTH = 200
    }
}

sealed interface WorkoutSummaryAction {
    data class UpdateDescription(val text: String) : WorkoutSummaryAction
    data object ShareToFeed : WorkoutSummaryAction
    data object ConfirmDone : WorkoutSummaryAction
}

sealed interface WorkoutSummaryEffect {
    data class NavigateToCreatePost(val workoutId: String) : WorkoutSummaryEffect
    data object NavigateBack : WorkoutSummaryEffect
    data class ShowMessage(val message: String) : WorkoutSummaryEffect
}
