package com.moviclub.app.features.auth

import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.data.repository.UserRepository
import com.moviclub.app.core.data.repository.UsernameAlreadyTakenException
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.AuthSessionResult
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.ModalityProgress
import com.moviclub.app.core.domain.model.SensorSensitivity
import com.moviclub.app.core.domain.model.UserPreferences
import com.moviclub.app.core.domain.model.UserProfile
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.sync.NotificationScheduler
import com.moviclub.app.features.auth.login.LoginAction
import com.moviclub.app.features.auth.login.LoginEffect
import com.moviclub.app.features.auth.login.LoginViewModel
import com.moviclub.app.features.auth.onboarding.OnboardingAction
import com.moviclub.app.features.auth.onboarding.OnboardingEffect
import com.moviclub.app.features.auth.onboarding.OnboardingStep
import com.moviclub.app.features.auth.onboarding.OnboardingViewModel
import com.moviclub.app.features.auth.onboarding.UsernameAvailability
import com.moviclub.app.features.auth.splash.SplashEffect
import com.moviclub.app.features.auth.splash.SplashViewModel
import com.moviclub.app.features.profile.ProfileAction
import com.moviclub.app.features.profile.ProfileEffect
import com.moviclub.app.features.profile.ProfileViewModel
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
class AuthViewModelsTest {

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
    fun splashNavigatesToLoginWhenUnauthenticated() = runTest(testDispatcher) {
        val fakeRepo = FakeAuthRepository(sessionResult = AuthSessionResult.Unauthenticated)
        val viewModel = SplashViewModel(fakeRepo)

        advanceUntilIdle()

        assertEquals(SplashEffect.NavigateToLogin, viewModel.effects.first())
        assertFalse(viewModel.uiState.value.isCheckingSession)
    }

    @Test
    fun splashNavigatesToHomeWhenLocalProfileIsComplete() = runTest(testDispatcher) {
        val profile = sampleUserProfile(username = "atleta_movi")
        val fakeRepo = FakeAuthRepository(
            sessionResult = AuthSessionResult.AuthenticatedComplete(profile)
        )
        val viewModel = SplashViewModel(fakeRepo)

        advanceUntilIdle()

        assertEquals(SplashEffect.NavigateToHome(false), viewModel.effects.first())
    }

    @Test
    fun splashShowsOfflineRetryWhenProfileMissingOffline() = runTest(testDispatcher) {
        val fakeRepo = FakeAuthRepository(
            sessionResult = AuthSessionResult.OfflineOrError(
                "Conecte-se à internet para carregar seu perfil."
            )
        )
        val viewModel = SplashViewModel(fakeRepo)

        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isOfflineBlocked)
        assertFalse(viewModel.uiState.value.isCheckingSession)
        assertEquals(
            "Conecte-se à internet para carregar seu perfil.",
            viewModel.uiState.value.errorMessage
        )
    }

    @Test
    fun loginShowsOfflineMessageWhenNoInternet() = runTest(testDispatcher) {
        val fakeRepo = FakeAuthRepository()
        val fakeNetwork = FakeNetworkMonitor(online = false)
        val viewModel = LoginViewModel(fakeRepo, fakeNetwork)

        viewModel.onAction(LoginAction.ContinueWithGoogleClicked)
        advanceUntilIdle()

        assertEquals(
            LoginEffect.ShowMessage("Sem conexão com a internet para login inicial."),
            viewModel.effects.first()
        )
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun loginWithExistingAccountNavigatesToHome() = runTest(testDispatcher) {
        val profile = sampleUserProfile(username = "lucas_run")
        val fakeRepo = FakeAuthRepository(
            signInResult = Result.success(AuthSessionResult.AuthenticatedComplete(profile)),
            triggerRestoringCallback = true
        )
        val fakeNetwork = FakeNetworkMonitor(online = true)
        val viewModel = LoginViewModel(fakeRepo, fakeNetwork)

        viewModel.onAction(LoginAction.GoogleIdTokenReceived("fake-google-id-token"))
        advanceUntilIdle()

        assertEquals(LoginEffect.NavigateToHome, viewModel.effects.first())
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun loginWithFirstAccessNavigatesToOnboarding() = runTest(testDispatcher) {
        val profile = sampleUserProfile(username = "")
        val fakeRepo = FakeAuthRepository(
            signInResult = Result.success(AuthSessionResult.NeedsOnboarding(profile))
        )
        val viewModel = LoginViewModel(fakeRepo, FakeNetworkMonitor(online = true))

        viewModel.onAction(LoginAction.GoogleIdTokenReceived("fake-google-id-token"))
        advanceUntilIdle()

        assertEquals(LoginEffect.NavigateToOnboarding, viewModel.effects.first())
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun loginCancellationShowsSnackbarAndResetsLoading() = runTest(testDispatcher) {
        val viewModel = LoginViewModel(
            authRepository = FakeAuthRepository(),
            networkMonitor = FakeNetworkMonitor(online = true)
        )

        viewModel.onAction(LoginAction.GoogleSignInCancelled)
        advanceUntilIdle()

        assertEquals(LoginEffect.ShowMessage("Login cancelado."), viewModel.effects.first())
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun onboardingValidatesUsernameAndAdvancesThroughAllSteps() = runTest(testDispatcher) {
        val initialProfile = sampleUserProfile(username = "")
        val completedProfile = sampleUserProfile(username = "lucas_run")
        val fakeRepo = FakeAuthRepository(
            currentProfile = initialProfile,
            usernameAvailable = true,
            completeOnboardingResult = Result.success(completedProfile)
        )
        val viewModel = OnboardingViewModel(fakeRepo, FakeNetworkMonitor(online = true))
        advanceUntilIdle()

        assertEquals("Atleta Teste", viewModel.uiState.value.displayName)

        viewModel.onAction(OnboardingAction.UsernameChanged("ab"))
        assertEquals(UsernameAvailability.InvalidFormat, viewModel.uiState.value.usernameAvailability)
        assertFalse(viewModel.uiState.value.canAdvanceFromIdentity)

        viewModel.onAction(OnboardingAction.UsernameChanged("@Lucas_Run"))
        advanceUntilIdle()
        assertEquals("lucas_run", viewModel.uiState.value.username)
        assertEquals(UsernameAvailability.Available, viewModel.uiState.value.usernameAvailability)
        assertTrue(viewModel.uiState.value.canAdvanceFromIdentity)

        viewModel.onAction(OnboardingAction.NextStepClicked)
        assertEquals(OnboardingStep.WEEKLY_GOAL, viewModel.uiState.value.currentStep)

        viewModel.onAction(OnboardingAction.WeeklyGoalTypeSelected(WeeklyGoalType.POINTS))
        assertEquals(GameRules.DEFAULT_WEEKLY_POINTS_TARGET, viewModel.uiState.value.weeklyGoalTarget)
        viewModel.onAction(OnboardingAction.WeeklyGoalTargetSelected(800))

        viewModel.onAction(OnboardingAction.NextStepClicked)
        assertEquals(OnboardingStep.PERMISSIONS, viewModel.uiState.value.currentStep)

        viewModel.onAction(OnboardingAction.ConfigureLaterClicked)
        advanceUntilIdle()

        assertEquals(OnboardingEffect.NavigateToHome, viewModel.effects.first())
        assertEquals("lucas_run", fakeRepo.lastCompletedUsername)
        assertEquals(WeeklyGoalType.POINTS, fakeRepo.lastCompletedGoalType)
        assertEquals(800, fakeRepo.lastCompletedGoalTarget)
    }

    @Test
    fun onboardingReturnsToIdentityWhenUsernameTakenDuringTransaction() = runTest(testDispatcher) {
        val fakeRepo = FakeAuthRepository(
            currentProfile = sampleUserProfile(username = ""),
            usernameAvailable = true,
            completeOnboardingResult = Result.failure(UsernameAlreadyTakenException())
        )
        val viewModel = OnboardingViewModel(fakeRepo, FakeNetworkMonitor(online = true))
        advanceUntilIdle()

        viewModel.onAction(OnboardingAction.UsernameChanged("lucas_run"))
        advanceUntilIdle()
        viewModel.onAction(OnboardingAction.NextStepClicked)
        viewModel.onAction(OnboardingAction.NextStepClicked)
        viewModel.onAction(OnboardingAction.ConfigureLaterClicked)
        advanceUntilIdle()

        assertEquals(OnboardingStep.IDENTITY, viewModel.uiState.value.currentStep)
        assertEquals(UsernameAvailability.Taken, viewModel.uiState.value.usernameAvailability)
    }

    @Test
    fun profileSignOutWarnsAboutPendingWorkoutsAndNavigatesToLoginOnConfirm() = runTest(testDispatcher) {
        val profile = sampleUserProfile(username = "lucas_run")
        val fakeAuthRepo = FakeAuthRepository(
            currentProfile = profile,
            pendingSyncCount = 2
        )
        val fakeUserRepo = FakeUserRepository(currentProfile = profile)
        val viewModel = ProfileViewModel(
            authRepository = fakeAuthRepo,
            userRepository = fakeUserRepo,
            networkMonitor = FakeNetworkMonitor(online = true),
            notificationScheduler = FakeNotificationScheduler()
        )
        val collectJob = launch { viewModel.uiState.collect {} }

        viewModel.onAction(ProfileAction.SignOutClicked)
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.showSignOutDialog)
        assertEquals(2, viewModel.uiState.value.pendingSyncCountAtSignOutPrompt)

        viewModel.onAction(ProfileAction.ConfirmSignOut)
        advanceUntilIdle()

        assertTrue(fakeAuthRepo.signOutCalled)
        assertEquals(ProfileEffect.NavigateToLogin, viewModel.effects.first())
        collectJob.cancel()
    }

    private fun sampleUserProfile(username: String) = UserProfile(
        uid = "uid-123",
        displayName = "Atleta Teste",
        username = username,
        photoUrl = null,
        profileScore = 72,
        currentStreak = 3,
        bestStreak = 5,
        lastWorkoutDate = "2026-12-02",
        weeklyGoalType = WeeklyGoalType.WORKOUTS_COUNT,
        weeklyGoalTarget = 3,
        lastWeeklyBonusWeekKey = null,
        currentMonthKey = "2026-12",
        currentMonthPoints = 450,
        currentLeague = League.BRONZE,
        totalWorkouts = 8,
        totalPoints = 1450L,
        totalActiveMinutes = 240L,
        modalityProgress = Modality.entries.associateWith { ModalityProgress(it) },
        isPublicOnGlobalRanking = true,
        createdAt = 1_700_000_000_000L
    )

    private class FakeNetworkMonitor(online: Boolean) : NetworkMonitor {
        private val onlineState = MutableStateFlow(online)
        override val isOnline: Flow<Boolean> = onlineState
        override fun isCurrentlyOnline(): Boolean = onlineState.value
    }

    private class FakeNotificationScheduler : NotificationScheduler {
        override fun syncDailyReminderSchedule(
            streakReminderEnabled: Boolean,
            rankingAlertsEnabled: Boolean,
            reminderHour: Int,
            reminderMinute: Int,
            replaceExisting: Boolean
        ) {}
        override fun scheduleNextDayReminder(
            streakReminderEnabled: Boolean,
            rankingAlertsEnabled: Boolean,
            reminderHour: Int,
            reminderMinute: Int
        ) {}
        override fun cancelAllReminders() {}
    }

    private class FakeAuthRepository(
        currentProfile: UserProfile? = null,
        private val pendingSyncCount: Int = 0,
        private val sessionResult: AuthSessionResult = AuthSessionResult.Unauthenticated,
        private val signInResult: Result<AuthSessionResult> =
            Result.success(AuthSessionResult.Unauthenticated),
        private val triggerRestoringCallback: Boolean = false,
        private val usernameAvailable: Boolean = true,
        private val completeOnboardingResult: Result<UserProfile> =
            Result.failure(IllegalStateException("Not configured"))
    ) : AuthRepository {
        private val profileFlow = MutableStateFlow(currentProfile)
        private val pendingFlow = MutableStateFlow(pendingSyncCount)

        var lastCompletedUsername: String? = null
        var lastCompletedGoalType: WeeklyGoalType? = null
        var lastCompletedGoalTarget: Int? = null
        var signOutCalled: Boolean = false

        override val currentUserUid: String? = currentProfile?.uid
        override fun observeCurrentUserProfile(): Flow<UserProfile?> = profileFlow
        override fun observePendingSyncCount(): Flow<Int> = pendingFlow
        override suspend fun getPendingSyncCount(): Int = pendingSyncCount
        override suspend fun resolveSession(): AuthSessionResult = sessionResult

        override suspend fun signInWithGoogleIdToken(
            idToken: String,
            onRestoringExistingAccount: () -> Unit
        ): Result<AuthSessionResult> {
            if (triggerRestoringCallback) onRestoringExistingAccount()
            return signInResult
        }

        override suspend fun checkUsernameAvailability(username: String): Result<Boolean> =
            Result.success(usernameAvailable)

        override suspend fun completeOnboarding(
            displayName: String,
            username: String,
            weeklyGoalType: WeeklyGoalType,
            weeklyGoalTarget: Int
        ): Result<UserProfile> {
            lastCompletedUsername = username
            lastCompletedGoalType = weeklyGoalType
            lastCompletedGoalTarget = weeklyGoalTarget
            return completeOnboardingResult
        }

        override suspend fun signOut() {
            signOutCalled = true
        }
    }

    private class FakeUserRepository(
        currentProfile: UserProfile? = null
    ) : UserRepository {
        private val profileFlow = MutableStateFlow(currentProfile)
        private val prefsFlow = MutableStateFlow(UserPreferences())

        override fun observeCurrentUserProfile(): Flow<UserProfile?> = profileFlow
        override fun observeUserPreferences(): Flow<UserPreferences> = prefsFlow
        override suspend fun updateDisplayName(displayName: String): Result<UserProfile> =
            Result.failure(IllegalStateException("Not configured"))
        override suspend fun updateWeeklyGoal(goalType: WeeklyGoalType, target: Int): Result<UserProfile> =
            Result.failure(IllegalStateException("Not configured"))
        override suspend fun updateGlobalRankingVisibility(isPublic: Boolean): Result<Boolean> = Result.success(isPublic)
        override suspend fun recalculateProfileScore(): Result<Int> = Result.success(0)
        override suspend fun setSensorSensitivity(sensitivity: SensorSensitivity) {}
        override suspend fun setKeepScreenOn(enabled: Boolean) {}
        override suspend fun setWorkoutFeedbackHaptics(enabled: Boolean) {}
        override suspend fun setNotifyStreakReminder(enabled: Boolean) {}
        override suspend fun setStreakReminderTime(hour: Int, minute: Int) {}
        override suspend fun setNotifyRankingAlerts(enabled: Boolean) {}
    }
}
