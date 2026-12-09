package com.moviclub.app.features.profile

import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.data.repository.UserRepository
import com.moviclub.app.core.domain.model.AuthSessionResult
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.ModalityProgress
import com.moviclub.app.core.domain.model.SensorSensitivity
import com.moviclub.app.core.domain.model.ThemeMode
import com.moviclub.app.core.domain.model.UserPreferences
import com.moviclub.app.core.domain.model.UserProfile
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.sync.NotificationScheduler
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
class ProfileViewModelTest {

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
    fun navigationActionsEmitExpectedEffects() = runTest(testDispatcher) {
        val viewModel = createViewModel()

        viewModel.onAction(ProfileAction.EditProfileClicked)
        assertEquals(ProfileEffect.NavigateToEditProfile, viewModel.effects.first())

        viewModel.onAction(ProfileAction.WorkoutPreferencesClicked)
        assertEquals(ProfileEffect.NavigateToWorkoutPreferences, viewModel.effects.first())

        viewModel.onAction(ProfileAction.SensorDiagnosticsClicked)
        assertEquals(ProfileEffect.NavigateToSensorDiagnostics, viewModel.effects.first())

        viewModel.onAction(ProfileAction.AboutClicked)
        assertEquals(ProfileEffect.NavigateToAbout, viewModel.effects.first())
    }

    @Test
    fun notificationSwitchesPersistPreferencesAndSyncScheduler() = runTest(testDispatcher) {
        val userRepo = FakeUserRepository(currentProfile = sampleProfile())
        val scheduler = FakeNotificationScheduler()
        val viewModel = createViewModel(
            userRepository = userRepo,
            notificationScheduler = scheduler
        )
        val collectJob = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.notifyStreakReminder)
        assertTrue(viewModel.uiState.value.notifyRankingAlerts)

        viewModel.onAction(ProfileAction.ToggleStreakReminder(false))
        viewModel.onAction(ProfileAction.ToggleRankingAlerts(false))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.notifyStreakReminder)
        assertFalse(viewModel.uiState.value.notifyRankingAlerts)
        assertEquals(false to false, scheduler.lastSyncedFlags)
        collectJob.cancel()
    }

    @Test
    fun selectingDailyReminderTimePersistsAndReschedulesWorker() = runTest(testDispatcher) {
        val userRepo = FakeUserRepository(currentProfile = sampleProfile())
        val scheduler = FakeNotificationScheduler()
        val viewModel = createViewModel(
            userRepository = userRepo,
            notificationScheduler = scheduler
        )
        val collectJob = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertEquals("19:00", viewModel.uiState.value.formattedReminderTime)

        viewModel.onAction(ProfileAction.ReminderTimeClicked)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isReminderTimeExpanded)

        viewModel.onAction(ProfileAction.ConfirmReminderTime(hour = 7, minute = 30))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isReminderTimeExpanded)
        assertEquals("07:30", viewModel.uiState.value.formattedReminderTime)
        assertEquals(7 to 30, scheduler.lastSyncedTime)
        assertEquals(
            ProfileEffect.ShowMessage("Horário do lembrete diário atualizado para 07:30."),
            viewModel.effects.first()
        )
        collectJob.cancel()
    }

    @Test
    fun privacyToggleUpdatesStateOnSuccessAndShowsMessageOnOfflineError() = runTest(testDispatcher) {
        val userRepo = FakeUserRepository(
            currentProfile = sampleProfile(isPublic = true),
            privacyResult = Result.failure(
                IllegalStateException("Conecte-se à internet para atualizar sua visibilidade no Ranking Global.")
            )
        )
        val viewModel = createViewModel(
            userRepository = userRepo,
            online = false
        )
        val collectJob = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        viewModel.onAction(ProfileAction.ToggleGlobalRankingVisibility(false))
        advanceUntilIdle()

        assertEquals(
            ProfileEffect.ShowMessage(
                "Conecte-se à internet para atualizar sua visibilidade no Ranking Global."
            ),
            viewModel.effects.first()
        )
        assertTrue(viewModel.uiState.value.isPublicOnGlobalRanking)
        assertFalse(viewModel.uiState.value.isUpdatingPrivacy)
        collectJob.cancel()
    }

    @Test
    fun syncBeforeSignOutDismissesDialogAndTriggersSyncWhenOnline() = runTest(testDispatcher) {
        var syncTriggered = false
        val viewModel = createViewModel(
            pendingSyncCount = 3,
            online = true,
            enqueueSyncBeforeSignOut = { syncTriggered = true }
        )
        val collectJob = launch { viewModel.uiState.collect {} }

        viewModel.onAction(ProfileAction.SignOutClicked)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.showSignOutDialog)
        assertEquals(3, viewModel.uiState.value.pendingSyncCountAtSignOutPrompt)

        viewModel.onAction(ProfileAction.SyncBeforeSignOutClicked)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showSignOutDialog)
        assertTrue(syncTriggered)
        assertEquals(
            ProfileEffect.ShowMessage("Sincronização iniciada. Aguarde a conclusão antes de sair."),
            viewModel.effects.first()
        )
        collectJob.cancel()
    }

    @Test
    fun syncBeforeSignOutShowsOfflineMessageWithoutTriggeringSync() = runTest(testDispatcher) {
        var syncTriggered = false
        val viewModel = createViewModel(
            pendingSyncCount = 2,
            online = false,
            enqueueSyncBeforeSignOut = { syncTriggered = true }
        )
        val collectJob = launch { viewModel.uiState.collect {} }

        viewModel.onAction(ProfileAction.SignOutClicked)
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.showSignOutDialog)

        viewModel.onAction(ProfileAction.SyncBeforeSignOutClicked)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.showSignOutDialog)
        assertFalse(syncTriggered)
        assertEquals(
            ProfileEffect.ShowMessage(
                "Sem conexão com a internet. Conecte-se para sincronizar seus treinos antes de sair."
            ),
            viewModel.effects.first()
        )
        collectJob.cancel()
    }

    @Test
    fun selectThemeModePersistsPreferenceAndUpdatesUiState() = runTest(testDispatcher) {
        val userRepo = FakeUserRepository(currentProfile = sampleProfile())
        val viewModel = createViewModel(userRepository = userRepo)
        val collectJob = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(ThemeMode.SYSTEM, viewModel.uiState.value.themeMode)

        viewModel.onAction(ProfileAction.SelectThemeMode(ThemeMode.DARK))
        advanceUntilIdle()

        assertEquals(ThemeMode.DARK, viewModel.uiState.value.themeMode)
        assertEquals(ThemeMode.DARK, userRepo.lastThemeMode)

        viewModel.onAction(ProfileAction.SelectThemeMode(ThemeMode.LIGHT))
        advanceUntilIdle()

        assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.themeMode)
        assertEquals(ThemeMode.LIGHT, userRepo.lastThemeMode)
        collectJob.cancel()
    }

    @Test
    fun toggleSocialAlertsPersistsPreferenceAndUpdatesUiState() = runTest(testDispatcher) {
        val userRepo = FakeUserRepository(currentProfile = sampleProfile())
        val viewModel = createViewModel(userRepository = userRepo)
        val collectJob = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.notifySocialAlerts)

        viewModel.onAction(ProfileAction.ToggleSocialAlerts(false))
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.notifySocialAlerts)
        assertEquals(false, userRepo.lastNotifySocialAlerts)

        viewModel.onAction(ProfileAction.ToggleSocialAlerts(true))
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.notifySocialAlerts)
        assertEquals(true, userRepo.lastNotifySocialAlerts)
        collectJob.cancel()
    }

    private fun createViewModel(
        userRepository: FakeUserRepository = FakeUserRepository(currentProfile = sampleProfile()),
        notificationScheduler: FakeNotificationScheduler = FakeNotificationScheduler(),
        pendingSyncCount: Int = 0,
        online: Boolean = true,
        enqueueSyncBeforeSignOut: () -> Unit = {}
    ): ProfileViewModel = ProfileViewModel(
        authRepository = FakeAuthRepository(pendingSyncCount = pendingSyncCount),
        userRepository = userRepository,
        networkMonitor = FakeNetworkMonitor(online = online),
        notificationScheduler = notificationScheduler,
        saveThemeMode = userRepository::setThemeMode,
        saveNotifySocialAlerts = userRepository::setNotifySocialAlerts,
        enqueueSyncBeforeSignOut = enqueueSyncBeforeSignOut
    )

    private fun sampleProfile(isPublic: Boolean = true) = UserProfile(
        uid = "uid-1",
        displayName = "Lucas Silva",
        username = "lucas_run",
        photoUrl = null,
        profileScore = 84,
        currentStreak = 4,
        bestStreak = 6,
        lastWorkoutDate = "2026-12-07",
        weeklyGoalType = WeeklyGoalType.WORKOUTS_COUNT,
        weeklyGoalTarget = 3,
        lastWeeklyBonusWeekKey = null,
        currentMonthKey = "2026-12",
        currentMonthPoints = 620,
        currentLeague = League.SILVER,
        totalWorkouts = 14,
        totalPoints = 2_400L,
        totalActiveMinutes = 420L,
        modalityProgress = Modality.entries.associateWith { ModalityProgress(it) },
        isPublicOnGlobalRanking = isPublic,
        createdAt = 1_700_000_000_000L
    )

    private class FakeNetworkMonitor(online: Boolean) : NetworkMonitor {
        private val state = MutableStateFlow(online)
        override val isOnline: Flow<Boolean> = state
        override fun isCurrentlyOnline(): Boolean = state.value
    }

    private class FakeNotificationScheduler : NotificationScheduler {
        var lastSyncedFlags: Pair<Boolean, Boolean>? = null
        var lastSyncedTime: Pair<Int, Int>? = null

        override fun syncDailyReminderSchedule(
            streakReminderEnabled: Boolean,
            rankingAlertsEnabled: Boolean,
            reminderHour: Int,
            reminderMinute: Int,
            replaceExisting: Boolean
        ) {
            lastSyncedFlags = streakReminderEnabled to rankingAlertsEnabled
            lastSyncedTime = reminderHour to reminderMinute
        }

        override fun scheduleNextDayReminder(
            streakReminderEnabled: Boolean,
            rankingAlertsEnabled: Boolean,
            reminderHour: Int,
            reminderMinute: Int
        ) {}

        override fun cancelAllReminders() {}
    }

    private class FakeAuthRepository(
        private val pendingSyncCount: Int = 0
    ) : AuthRepository {
        private val pendingFlow = MutableStateFlow(pendingSyncCount)
        override val currentUserUid: String = "uid-1"
        override fun observeCurrentUserProfile(): Flow<UserProfile?> = MutableStateFlow(null)
        override fun observePendingSyncCount(): Flow<Int> = pendingFlow
        override suspend fun getPendingSyncCount(): Int = pendingSyncCount
        override suspend fun resolveSession(): AuthSessionResult = AuthSessionResult.Unauthenticated
        override suspend fun signInWithGoogleIdToken(
            idToken: String,
            onRestoringExistingAccount: () -> Unit
        ): Result<AuthSessionResult> = Result.failure(IllegalStateException("Unused"))
        override suspend fun checkUsernameAvailability(username: String): Result<Boolean> = Result.success(true)
        override suspend fun completeOnboarding(
            displayName: String,
            username: String,
            weeklyGoalType: WeeklyGoalType,
            weeklyGoalTarget: Int
        ): Result<UserProfile> = Result.failure(IllegalStateException("Unused"))
        override suspend fun signOut() {}
    }

    private class FakeUserRepository(
        currentProfile: UserProfile? = null,
        private val privacyResult: Result<Boolean>? = null
    ) : UserRepository {
        private val profileFlow = MutableStateFlow(currentProfile)
        private val prefsFlow = MutableStateFlow(UserPreferences())
        var lastThemeMode: ThemeMode? = null
        var lastNotifySocialAlerts: Boolean? = null

        suspend fun setThemeMode(mode: ThemeMode) {
            lastThemeMode = mode
            prefsFlow.value = prefsFlow.value.copy(themeMode = mode)
        }

        suspend fun setNotifySocialAlerts(enabled: Boolean) {
            lastNotifySocialAlerts = enabled
            prefsFlow.value = prefsFlow.value.copy(notifySocialAlerts = enabled)
        }

        override fun observeCurrentUserProfile(): Flow<UserProfile?> = profileFlow
        override fun observeUserPreferences(): Flow<UserPreferences> = prefsFlow
        override suspend fun updateDisplayName(displayName: String): Result<UserProfile> =
            Result.failure(IllegalStateException("Unused"))
        override suspend fun updateWeeklyGoal(goalType: WeeklyGoalType, target: Int): Result<UserProfile> =
            Result.failure(IllegalStateException("Unused"))
        override suspend fun updateGlobalRankingVisibility(isPublic: Boolean): Result<Boolean> {
            val result = privacyResult ?: Result.success(isPublic)
            if (result.isSuccess) {
                profileFlow.value = profileFlow.value?.copy(isPublicOnGlobalRanking = isPublic)
            }
            return result
        }
        override suspend fun recalculateProfileScore(): Result<Int> = Result.success(84)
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
