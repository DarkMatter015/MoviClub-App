package com.moviclub.app.features.auth

import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.domain.model.AuthSessionResult
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.ModalityProgress
import com.moviclub.app.core.domain.model.UserProfile
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.features.auth.login.LoginAction
import com.moviclub.app.features.auth.login.LoginEffect
import com.moviclub.app.features.auth.login.LoginViewModel
import com.moviclub.app.features.auth.splash.SplashEffect
import com.moviclub.app.features.auth.splash.SplashViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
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

        assertEquals(SplashEffect.NavigateToHome, viewModel.effects.first())
    }

    @Test
    fun splashShowsOfflineRetryWhenProfileMissingOffline() = runTest(testDispatcher) {
        val fakeRepo = FakeAuthRepository(sessionResult = AuthSessionResult.OfflineProfileMissing)
        val viewModel = SplashViewModel(fakeRepo)

        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isOfflineBlocked)
        assertFalse(viewModel.uiState.value.isCheckingSession)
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

    private class FakeNetworkMonitor(private val online: Boolean) : NetworkMonitor {
        override val isOnline: Flow<Boolean> = MutableStateFlow(online)
        override fun isCurrentlyOnline(): Boolean = online
    }

    private class FakeAuthRepository(
        private val sessionResult: AuthSessionResult = AuthSessionResult.Unauthenticated,
        private val signInResult: Result<AuthSessionResult> =
            Result.success(AuthSessionResult.Unauthenticated),
        private val triggerRestoringCallback: Boolean = false
    ) : AuthRepository {
        override val currentUserUid: String? = null
        override fun observeCurrentUserProfile(): Flow<UserProfile?> = MutableStateFlow(null)
        override suspend fun resolveSession(): AuthSessionResult = sessionResult

        override suspend fun signInWithGoogleIdToken(
            idToken: String,
            onRestoringExistingAccount: () -> Unit
        ): Result<AuthSessionResult> {
            if (triggerRestoringCallback) onRestoringExistingAccount()
            return signInResult
        }

        override suspend fun signOut() = Unit
    }
}
