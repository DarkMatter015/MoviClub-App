package com.moviclub.app.features.profile

import com.moviclub.app.core.data.repository.UserRepository
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.ModalityProgress
import com.moviclub.app.core.domain.model.SensorSensitivity
import com.moviclub.app.core.domain.model.UserPreferences
import com.moviclub.app.core.domain.model.UserProfile
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.util.DateTimeKeys
import com.moviclub.app.features.profile.edit.EditProfileAction
import com.moviclub.app.features.profile.edit.EditProfileEffect
import com.moviclub.app.features.profile.edit.EditProfileViewModel
import com.moviclub.app.features.profile.preferences.WorkoutPreferencesAction
import com.moviclub.app.features.profile.preferences.WorkoutPreferencesViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileSubScreensViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun editProfileLoadsInitialDataWithLockedUsernameAndDisablesSaveUntilDisplayNameChanges() =
        runTest(testDispatcher) {
            val repo = FakeUserRepository(sampleProfile())
            val viewModel = EditProfileViewModel(repo)

            advanceUntilIdle()

            val state = viewModel.uiState.value
            assertFalse(state.isLoading)
            assertEquals("Lucas Silva", state.displayName)
            assertEquals("lucas_run", state.username)
            assertFalse(state.canSave)
        }

    @Test
    fun editProfileValidatesAndSavesDisplayNameKeepingUsernameImmutable() =
        runTest(testDispatcher) {
            val repo = FakeUserRepository(sampleProfile())
            val viewModel = EditProfileViewModel(repo)
            advanceUntilIdle()

            viewModel.onAction(EditProfileAction.DisplayNameChanged("A"))
            assertFalse(viewModel.uiState.value.isDisplayNameValid)
            assertFalse(viewModel.uiState.value.canSave)

            viewModel.onAction(EditProfileAction.DisplayNameChanged("Lucas Runner"))
            assertTrue(viewModel.uiState.value.isDisplayNameValid)
            assertTrue(viewModel.uiState.value.canSave)

            viewModel.onAction(EditProfileAction.SaveClicked)
            advanceUntilIdle()

            assertEquals(EditProfileEffect.ProfileSaved, viewModel.effects.first())
            assertEquals("Lucas Runner", repo.lastUpdatedDisplayName)
            assertEquals("lucas_run", viewModel.uiState.value.username)
        }

    @Test
    fun workoutPreferencesSwitchesGoalTypePresetsAndTogglesRecordingOptions() = runTest(testDispatcher) {
        val currentWeek = DateTimeKeys.currentWeekKey()
        val repo = FakeUserRepository(sampleProfile(lastWeeklyBonusWeekKey = currentWeek))
        val viewModel = WorkoutPreferencesViewModel(repo)
        val collectJob = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isWeeklyBonusAlreadyClaimedThisWeek)
        assertEquals(WeeklyGoalType.WORKOUTS_COUNT, viewModel.uiState.value.weeklyGoalType)
        assertEquals(3, viewModel.uiState.value.weeklyGoalTarget)

        viewModel.onAction(WorkoutPreferencesAction.GoalTypeSelected(WeeklyGoalType.POINTS))
        advanceUntilIdle()
        assertEquals(WeeklyGoalType.POINTS, viewModel.uiState.value.weeklyGoalType)
        assertEquals(GameRules.DEFAULT_WEEKLY_POINTS_TARGET, viewModel.uiState.value.weeklyGoalTarget)

        viewModel.onAction(WorkoutPreferencesAction.GoalTargetSelected(1000))
        advanceUntilIdle()
        assertEquals(1000, viewModel.uiState.value.weeklyGoalTarget)

        viewModel.onAction(WorkoutPreferencesAction.ToggleFeedbackHaptics(false))
        viewModel.onAction(WorkoutPreferencesAction.ToggleKeepScreenOn(false))
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.workoutFeedbackHaptics)
        assertFalse(viewModel.uiState.value.keepScreenOn)

        collectJob.cancel()
    }

    private fun sampleProfile(lastWeeklyBonusWeekKey: String? = null) = UserProfile(
        uid = "uid-1",
        displayName = "Lucas Silva",
        username = "lucas_run",
        photoUrl = null,
        profileScore = 80,
        currentStreak = 3,
        bestStreak = 6,
        lastWorkoutDate = "2026-12-07",
        weeklyGoalType = WeeklyGoalType.WORKOUTS_COUNT,
        weeklyGoalTarget = 3,
        lastWeeklyBonusWeekKey = lastWeeklyBonusWeekKey,
        currentMonthKey = "2026-12",
        currentMonthPoints = 550,
        currentLeague = League.SILVER,
        totalWorkouts = 10,
        totalPoints = 2_000L,
        totalActiveMinutes = 300L,
        modalityProgress = Modality.entries.associateWith { ModalityProgress(it) },
        isPublicOnGlobalRanking = true,
        createdAt = 1_700_000_000_000L
    )

    private class FakeUserRepository(
        currentProfile: UserProfile
    ) : UserRepository {
        private val profileFlow = MutableStateFlow<UserProfile?>(currentProfile)
        private val prefsFlow = MutableStateFlow(UserPreferences())

        var lastUpdatedDisplayName: String? = null

        override fun observeCurrentUserProfile(): Flow<UserProfile?> = profileFlow
        override fun observeUserPreferences(): Flow<UserPreferences> = prefsFlow

        override suspend fun updateDisplayName(displayName: String): Result<UserProfile> {
            lastUpdatedDisplayName = displayName.trim()
            val updated = profileFlow.value!!.copy(displayName = displayName.trim())
            profileFlow.value = updated
            return Result.success(updated)
        }

        override suspend fun updateWeeklyGoal(goalType: WeeklyGoalType, target: Int): Result<UserProfile> {
            val updated = profileFlow.value!!.copy(
                weeklyGoalType = goalType,
                weeklyGoalTarget = target
            )
            profileFlow.value = updated
            return Result.success(updated)
        }

        override suspend fun updateGlobalRankingVisibility(isPublic: Boolean): Result<Boolean> =
            Result.success(isPublic)

        override suspend fun recalculateProfileScore(): Result<Int> = Result.success(80)

        override suspend fun setSensorSensitivity(sensitivity: SensorSensitivity) {
            prefsFlow.value = prefsFlow.value.copy(sensorSensitivity = sensitivity)
        }

        override suspend fun setKeepScreenOn(enabled: Boolean) {
            prefsFlow.value = prefsFlow.value.copy(keepScreenOn = enabled)
        }

        override suspend fun setWorkoutFeedbackHaptics(enabled: Boolean) {
            prefsFlow.value = prefsFlow.value.copy(workoutFeedbackHaptics = enabled)
        }

        override suspend fun setNotifyStreakReminder(enabled: Boolean) {
            prefsFlow.value = prefsFlow.value.copy(notifyStreakReminder = enabled)
        }

        override suspend fun setStreakReminderTime(hour: Int, minute: Int) {
            prefsFlow.value = prefsFlow.value.copy(
                streakReminderHour = hour,
                streakReminderMinute = minute
            )
        }

        override suspend fun setNotifyRankingAlerts(enabled: Boolean) {
            prefsFlow.value = prefsFlow.value.copy(notifyRankingAlerts = enabled)
        }
    }
}
