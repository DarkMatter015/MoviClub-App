package com.moviclub.app.features.profile.preferences

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.moviclub.app.core.data.local.dao.UserDao
import com.moviclub.app.core.data.local.prefs.UserPreferencesDataStore
import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.util.DispatcherProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

@Immutable
data class WorkoutPreferencesUiState(
    val goalType: WeeklyGoalType = WeeklyGoalType.WORKOUTS_COUNT,
    val weeklyGoalTarget: Int = GameRules.DEFAULT_WEEKLY_WORKOUTS_TARGET,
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

@HiltViewModel
class WorkoutPreferencesViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userDao: UserDao,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val firestore: FirebaseFirestore,
    private val dispatchers: DispatcherProvider
) : ViewModel() {

    private val soundAlerts = MutableStateFlow(false)

    private val effects = Channel<WorkoutPreferencesEffect>(Channel.BUFFERED)
    val effect: Flow<WorkoutPreferencesEffect> = effects.receiveAsFlow()

    val uiState: StateFlow<WorkoutPreferencesUiState> = combine(
        authRepository.observeCurrentUserProfile(),
        preferencesDataStore.workoutFeedbackHaptics,
        preferencesDataStore.keepScreenOn,
        soundAlerts
    ) { profile, haptics, keepScreenOn, sound ->
        WorkoutPreferencesUiState(
            goalType = profile?.weeklyGoalType ?: WeeklyGoalType.WORKOUTS_COUNT,
            weeklyGoalTarget = profile?.weeklyGoalTarget ?: GameRules.DEFAULT_WEEKLY_WORKOUTS_TARGET,
            hapticsEnabled = haptics,
            soundAlertsEnabled = sound,
            keepScreenOn = keepScreenOn
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WorkoutPreferencesUiState()
    )

    fun onAction(action: WorkoutPreferencesAction) {
        when (action) {
            is WorkoutPreferencesAction.SelectGoalType -> {
                val defaultTarget = when (action.type) {
                    WeeklyGoalType.WORKOUTS_COUNT -> GameRules.DEFAULT_WEEKLY_WORKOUTS_TARGET
                    WeeklyGoalType.POINTS -> GameRules.DEFAULT_WEEKLY_POINTS_TARGET
                }
                persistWeeklyGoal(action.type, defaultTarget)
            }

            is WorkoutPreferencesAction.SelectGoalTarget -> {
                persistWeeklyGoal(uiState.value.goalType, action.target)
            }

            is WorkoutPreferencesAction.ToggleHaptics -> {
                viewModelScope.launch { preferencesDataStore.setWorkoutFeedbackHaptics(action.enabled) }
            }

            is WorkoutPreferencesAction.ToggleSoundAlerts -> {
                soundAlerts.value = action.enabled
            }

            is WorkoutPreferencesAction.ToggleKeepScreenOn -> {
                viewModelScope.launch { preferencesDataStore.setKeepScreenOn(action.enabled) }
            }

            WorkoutPreferencesAction.Back -> {
                viewModelScope.launch { effects.send(WorkoutPreferencesEffect.NavigateBack) }
            }
        }
    }

    private fun persistWeeklyGoal(type: WeeklyGoalType, target: Int) {
        viewModelScope.launch {
            withContext(dispatchers.io) {
                val uid = preferencesDataStore.getActiveUid()
                    ?: authRepository.currentUserUid
                    ?: return@withContext
                val existing = userDao.getProfile(uid) ?: return@withContext
                userDao.upsertProfile(
                    existing.copy(
                        weeklyGoalType = type.name,
                        weeklyGoalTarget = target,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                runCatching {
                    firestore.collection("users")
                        .document(uid)
                        .set(
                            mapOf(
                                "weeklyGoalType" to type.name,
                                "weeklyGoalTarget" to target,
                                "updatedAt" to Timestamp.now()
                            ),
                            SetOptions.merge()
                        )
                        .await()
                }
            }
        }
    }
}
