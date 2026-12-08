package com.moviclub.app.features.workout.summary

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.repository.WorkoutRepository
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.util.PolylineCodec
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class WorkoutSummaryViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val workoutRepository: WorkoutRepository,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    private val workoutId: String = savedStateHandle.get<String>("workoutId").orEmpty()

    private val _uiState = MutableStateFlow(
        WorkoutSummaryUiState(isOnline = networkMonitor.isCurrentlyOnline())
    )
    val uiState: StateFlow<WorkoutSummaryUiState> = _uiState.asStateFlow()

    private val _effects = Channel<WorkoutSummaryEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var hasCompletedExit = false

    init {
        networkMonitor.isOnline
            .onEach { online -> _uiState.update { it.copy(isOnline = online) } }
            .launchIn(viewModelScope)

        loadWorkout()
    }

    private fun loadWorkout() {
        if (workoutId.isBlank()) {
            _uiState.update { it.copy(isLoading = false) }
            return
        }
        viewModelScope.launch {
            val workout = workoutRepository.getWorkoutById(workoutId)
            val points = workout?.routePolyline
                ?.takeIf { it.isNotBlank() }
                ?.let { PolylineCodec.decode(it) }
                ?: emptyList()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    workout = workout,
                    routePoints = points,
                    description = workout?.description.orEmpty()
                )
            }
        }
    }

    fun onAction(action: WorkoutSummaryAction) {
        when (action) {
            is WorkoutSummaryAction.UpdateDescription -> {
                val limited = action.text.take(WorkoutSummaryUiState.MAX_DESCRIPTION_LENGTH)
                _uiState.update { it.copy(description = limited) }
            }

            WorkoutSummaryAction.ShareToFeed -> completeAndNavigate(shareToFeed = true)
            WorkoutSummaryAction.ConfirmDone -> completeAndNavigate(shareToFeed = false)
        }
    }

    private fun completeAndNavigate(shareToFeed: Boolean) {
        if (hasCompletedExit || _uiState.value.isSubmitting) return
        hasCompletedExit = true
        _uiState.update { it.copy(isSubmitting = true) }

        viewModelScope.launch {
            val description = _uiState.value.description.trim()
            if (workoutId.isNotBlank() && _uiState.value.workout?.canEditOrDelete == true) {
                workoutRepository.updateUnsyncedDescription(workoutId, description)
            }
            workoutRepository.enqueueSync()
            _uiState.update { it.copy(isSubmitting = false) }

            if (shareToFeed && workoutId.isNotBlank()) {
                _effects.send(WorkoutSummaryEffect.NavigateToCreatePost(workoutId))
            } else {
                _effects.send(WorkoutSummaryEffect.NavigateBack)
            }
        }
    }
}
