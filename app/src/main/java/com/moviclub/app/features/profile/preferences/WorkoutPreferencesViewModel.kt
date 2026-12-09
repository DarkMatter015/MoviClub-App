package com.moviclub.app.features.profile.preferences

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.repository.UserRepository
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.util.DateTimeKeys
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel de metas semanais e preferências de gravação de treino (vibração tátil e manter tela ligada).
 * Persiste mudanças de meta no repositório (local + nuvem) e preferências de hardware no DataStore.
 */
@HiltViewModel
class WorkoutPreferencesViewModel @Inject constructor(
    private val userRepository: UserRepository
) : ViewModel() {

    private val isSavingGoal = MutableStateFlow(false)

    private val _effects = Channel<WorkoutPreferencesEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    val uiState: StateFlow<WorkoutPreferencesUiState> = combine(
        userRepository.observeCurrentUserProfile(),
        userRepository.observeUserPreferences(),
        isSavingGoal
    ) { profile, prefs, saving ->
        val currentWeekKey = DateTimeKeys.currentWeekKey()
        val goalType = profile?.weeklyGoalType ?: WeeklyGoalType.WORKOUTS_COUNT
        val goalTarget = profile?.weeklyGoalTarget ?: when (goalType) {
            WeeklyGoalType.WORKOUTS_COUNT -> GameRules.DEFAULT_WEEKLY_WORKOUTS_TARGET
            WeeklyGoalType.POINTS -> GameRules.DEFAULT_WEEKLY_POINTS_TARGET
        }
        WorkoutPreferencesUiState(
            weeklyGoalType = goalType,
            weeklyGoalTarget = goalTarget,
            isWeeklyBonusAlreadyClaimedThisWeek = profile?.lastWeeklyBonusWeekKey == currentWeekKey,
            workoutFeedbackHaptics = prefs.workoutFeedbackHaptics,
            keepScreenOn = prefs.keepScreenOn,
            isSavingGoal = saving
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WorkoutPreferencesUiState()
    )

    fun onAction(action: WorkoutPreferencesAction) {
        when (action) {
            is WorkoutPreferencesAction.GoalTypeSelected -> selectGoalType(action.type)
            is WorkoutPreferencesAction.GoalTargetSelected -> selectGoalTarget(action.target)
            is WorkoutPreferencesAction.ToggleFeedbackHaptics -> toggleFeedbackHaptics(action.enabled)
            is WorkoutPreferencesAction.ToggleKeepScreenOn -> toggleKeepScreenOn(action.enabled)
        }
    }

    private fun selectGoalType(type: WeeklyGoalType) {
        val current = uiState.value
        if (current.weeklyGoalType == type) return

        // Ao trocar o tipo de meta, preserva o alvo apenas se ele também existir nos presets do novo tipo;
        // caso contrário aplica o valor padrão recomendado.
        val presets = presetsFor(type)
        val nextTarget = if (current.weeklyGoalTarget in presets) {
            current.weeklyGoalTarget
        } else {
            defaultTargetFor(type)
        }
        persistWeeklyGoal(type, nextTarget)
    }

    private fun selectGoalTarget(target: Int) {
        val current = uiState.value
        if (current.weeklyGoalTarget == target) return
        persistWeeklyGoal(current.weeklyGoalType, target)
    }

    private fun persistWeeklyGoal(type: WeeklyGoalType, target: Int) {
        viewModelScope.launch {
            isSavingGoal.value = true
            val result = userRepository.updateWeeklyGoal(type, target)
            isSavingGoal.value = false

            result.onFailure { error ->
                _effects.send(
                    WorkoutPreferencesEffect.ShowMessage(
                        error.message ?: "Não foi possível atualizar sua meta semanal."
                    )
                )
            }
        }
    }

    private fun toggleFeedbackHaptics(enabled: Boolean) {
        viewModelScope.launch {
            userRepository.setWorkoutFeedbackHaptics(enabled)
        }
    }

    private fun toggleKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch {
            userRepository.setKeepScreenOn(enabled)
        }
    }

    private fun presetsFor(type: WeeklyGoalType): List<Int> = when (type) {
        WeeklyGoalType.WORKOUTS_COUNT -> GameRules.WEEKLY_WORKOUTS_PRESETS
        WeeklyGoalType.POINTS -> GameRules.WEEKLY_POINTS_PRESETS
    }

    private fun defaultTargetFor(type: WeeklyGoalType): Int = when (type) {
        WeeklyGoalType.WORKOUTS_COUNT -> GameRules.DEFAULT_WEEKLY_WORKOUTS_TARGET
        WeeklyGoalType.POINTS -> GameRules.DEFAULT_WEEKLY_POINTS_TARGET
    }
}
