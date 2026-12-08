package com.moviclub.app.features.home

import androidx.compose.runtime.Immutable
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.WeeklyGoalType

@Immutable
data class HomeUiState(
    val firstName: String = "atleta",
    val effectiveStreak: Int = 0,
    val trainedToday: Boolean = false,
    val pendingSyncCount: Int = 0,
    val weeklyGoalType: WeeklyGoalType = WeeklyGoalType.WORKOUTS_COUNT,
    val weeklyGoalTarget: Int = GameRules.DEFAULT_WEEKLY_WORKOUTS_TARGET,
    val weeklyCurrentProgress: Int = 0,
    val currentLeague: League = League.BRONZE,
    val currentMonthPoints: Int = 0
) {
    val weeklyProgressFraction: Float
        get() = if (weeklyGoalTarget <= 0) {
            0f
        } else {
            (weeklyCurrentProgress.toFloat() / weeklyGoalTarget).coerceIn(0f, 1f)
        }

    val isWeeklyGoalCompleted: Boolean
        get() = weeklyGoalTarget > 0 && weeklyCurrentProgress >= weeklyGoalTarget
}
