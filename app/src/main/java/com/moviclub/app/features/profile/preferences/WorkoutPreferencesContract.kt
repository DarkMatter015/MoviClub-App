package com.moviclub.app.features.profile.preferences

import androidx.compose.runtime.Immutable
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.WeeklyGoalType

@Immutable
data class WorkoutPreferencesUiState(
    val weeklyGoalType: WeeklyGoalType = WeeklyGoalType.WORKOUTS_COUNT,
    val weeklyGoalTarget: Int = GameRules.DEFAULT_WEEKLY_WORKOUTS_TARGET,
    val isWeeklyBonusAlreadyClaimedThisWeek: Boolean = false,
    val workoutFeedbackHaptics: Boolean = true,
    val keepScreenOn: Boolean = true,
    val isSavingGoal: Boolean = false
)

sealed interface WorkoutPreferencesAction {
    data class GoalTypeSelected(val type: WeeklyGoalType) : WorkoutPreferencesAction
    data class GoalTargetSelected(val target: Int) : WorkoutPreferencesAction
    data class ToggleFeedbackHaptics(val enabled: Boolean) : WorkoutPreferencesAction
    data class ToggleKeepScreenOn(val enabled: Boolean) : WorkoutPreferencesAction
}

sealed interface WorkoutPreferencesEffect {
    data class ShowMessage(val message: String) : WorkoutPreferencesEffect
}
