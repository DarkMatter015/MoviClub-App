package com.moviclub.app.features.profile.preferences

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.domain.model.WeeklyGoalType
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class WorkoutPreferencesUiState(
    val goalType: WeeklyGoalType = WeeklyGoalType.WORKOUTS_COUNT,
    val weeklyGoalTarget: Int = 3,
    val hapticsEnabled: Boolean = true,
    val soundAlertsEnabled: Boolean = false,
    val keepScreenOn: Boolean = true
) {
    val targetOptions: List<Int>
        get() = when (goalType) {
            WeeklyGoalType.WORKOUTS_COUNT -> listOf(3, 4, 5, 6)
            WeeklyGoalType.POINTS -> listOf(300, 500, 800, 1200)
        }
}

sealed interface WorkoutPreferencesAction {
    data class SelectGoalType(val type: WeeklyGoalType) : WorkoutPreferencesAction
    data class SelectGoalTarget(val target: Int) : WorkoutPreferencesAction
    data class ToggleHaptics(val enabled: Boolean) : WorkoutPreferencesAction
    data class ToggleSoundAlerts(val enabled: Boolean) : WorkoutPreferencesAction
    data class ToggleKeepScreenOn(val enabled: Boolean) : WorkoutPreferencesAction
    data object Back : WorkoutPreferencesAction
}

sealed interface WorkoutPreferencesEffect {
    data object NavigateBack : WorkoutPreferencesEffect
}

class WorkoutPreferencesViewModel(
    initialState: WorkoutPreferencesUiState = WorkoutPreferencesUiState()
) : ViewModel() {

    private val _uiState = MutableStateFlow(initialState)
    val uiState: StateFlow<WorkoutPreferencesUiState> = _uiState.asStateFlow()

    private val effects = Channel<WorkoutPreferencesEffect>(Channel.BUFFERED)
    val effect: Flow<WorkoutPreferencesEffect> = effects.receiveAsFlow()

    fun onAction(action: WorkoutPreferencesAction) {
        when (action) {
            is WorkoutPreferencesAction.SelectGoalType -> {
                val defaultTarget = when (action.type) {
                    WeeklyGoalType.WORKOUTS_COUNT -> 3
                    WeeklyGoalType.POINTS -> 500
                }
                _uiState.update { it.copy(goalType = action.type, weeklyGoalTarget = defaultTarget) }
                // TODO: persistir weekly_goal_type e weekly_goal_target no Room/Firestore.
            }

            is WorkoutPreferencesAction.SelectGoalTarget -> {
                _uiState.update { it.copy(weeklyGoalTarget = action.target) }
                // TODO: persistir weekly_goal_target no Room/Firestore.
            }

            is WorkoutPreferencesAction.ToggleHaptics -> {
                _uiState.update { it.copy(hapticsEnabled = action.enabled) }
                // TODO: persistir workout_feedback_haptics no Preferences DataStore.
            }

            is WorkoutPreferencesAction.ToggleSoundAlerts -> {
                _uiState.update { it.copy(soundAlertsEnabled = action.enabled) }
            }

            is WorkoutPreferencesAction.ToggleKeepScreenOn -> {
                _uiState.update { it.copy(keepScreenOn = action.enabled) }
                // TODO: persistir keep_screen_on no Preferences DataStore.
            }

            WorkoutPreferencesAction.Back -> {
                viewModelScope.launch { effects.send(WorkoutPreferencesEffect.NavigateBack) }
            }
        }
    }
}
