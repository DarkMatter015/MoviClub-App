package com.moviclub.app.features.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.local.dao.WorkoutDao
import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.util.DateTimeKeys
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class HomeViewModel @Inject constructor(
    authRepository: AuthRepository,
    workoutDao: WorkoutDao
) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<HomeUiState> = authRepository.observeCurrentUserProfile()
        .flatMapLatest { profile ->
            if (profile == null) {
                flowOf(HomeUiState())
            } else {
                val weekKey = DateTimeKeys.currentWeekKey()
                combine(
                    workoutDao.observeWorkoutsByWeek(profile.uid, weekKey),
                    authRepository.observePendingSyncCount()
                ) { weekWorkouts, pendingCount ->
                    val firstName = profile.displayName
                        .trim()
                        .split(Regex("\\s+"))
                        .firstOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: "atleta"
                    val todayKey = DateTimeKeys.todayLocalDateKey()
                    val trainedToday = profile.lastWorkoutDate == todayKey
                    val effectiveStreak = DateTimeKeys.effectiveStreak(
                        currentStreak = profile.currentStreak,
                        lastWorkoutDate = profile.lastWorkoutDate
                    )
                    val weeklyProgress = when (profile.weeklyGoalType) {
                        WeeklyGoalType.WORKOUTS_COUNT -> weekWorkouts.size
                        WeeklyGoalType.POINTS -> weekWorkouts.sumOf { it.points }
                    }

                    HomeUiState(
                        firstName = firstName,
                        effectiveStreak = effectiveStreak,
                        trainedToday = trainedToday,
                        pendingSyncCount = pendingCount,
                        weeklyGoalType = profile.weeklyGoalType,
                        weeklyGoalTarget = profile.weeklyGoalTarget,
                        weeklyCurrentProgress = weeklyProgress,
                        currentLeague = profile.currentLeague,
                        currentMonthPoints = profile.currentMonthPoints
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState()
        )
}
