package com.moviclub.app.features.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.moviclub.app.core.data.local.dao.UserDao
import com.moviclub.app.core.data.local.prefs.UserPreferencesDataStore
import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.util.DispatcherProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private class ProfileSettingsDeps(
    val userDao: UserDao,
    val preferencesDataStore: UserPreferencesDataStore,
    val firestore: FirebaseFirestore,
    val dispatchers: DispatcherProvider
)

@HiltViewModel
class ProfileViewModel private constructor(
    private val authRepository: AuthRepository,
    private val settingsDeps: ProfileSettingsDeps?
) : ViewModel() {

    private val userDao: UserDao? get() = settingsDeps?.userDao
    private val preferencesDataStore: UserPreferencesDataStore? get() = settingsDeps?.preferencesDataStore
    private val firestore: FirebaseFirestore? get() = settingsDeps?.firestore
    private val dispatchers: DispatcherProvider? get() = settingsDeps?.dispatchers

    @Inject
    constructor(
        authRepository: AuthRepository,
        userDao: UserDao,
        preferencesDataStore: UserPreferencesDataStore,
        firestore: FirebaseFirestore,
        dispatchers: DispatcherProvider
    ) : this(
        authRepository = authRepository,
        settingsDeps = ProfileSettingsDeps(
            userDao = userDao,
            preferencesDataStore = preferencesDataStore,
            firestore = firestore,
            dispatchers = dispatchers
        )
    )

    internal constructor(authRepository: AuthRepository) : this(
        authRepository = authRepository,
        settingsDeps = null
    )

    private data class LogoutDialogState(
        val showDialog: Boolean = false,
        val pendingCountAtPrompt: Int = 0,
        val isSigningOut: Boolean = false
    )

    private val logoutState = MutableStateFlow(LogoutDialogState())

    private val effects = Channel<ProfileEffect>(Channel.BUFFERED)
    val effect: Flow<ProfileEffect> = effects.receiveAsFlow()

    val uiState: StateFlow<ProfileUiState> = combine(
        authRepository.observeCurrentUserProfile(),
        authRepository.observePendingSyncCount(),
        preferencesDataStore?.notifyStreakReminder ?: flowOf(true),
        preferencesDataStore?.notifyRankingAlerts ?: flowOf(true),
        logoutState
    ) { profile, pendingCount, streakReminder, rankingAlerts, dialogState ->
        ProfileUiState(
            displayName = profile?.displayName?.ifBlank { "Atleta MoviClub" } ?: "Atleta MoviClub",
            username = profile?.username.orEmpty(),
            photoUrl = profile?.photoUrl,
            profileScore = (profile?.profileScore ?: 0).coerceIn(0, 100),
            bestStreakDays = profile?.bestStreak ?: 0,
            totalWorkouts = profile?.totalWorkouts ?: 0,
            currentLeague = profile?.currentLeague ?: League.BRONZE,
            pendingSyncCount = pendingCount.coerceAtLeast(0),
            streakReminderEnabled = streakReminder,
            rankingAlertsEnabled = rankingAlerts,
            isPublicOnGlobalRanking = profile?.isPublicOnGlobalRanking ?: true,
            showLogoutDialog = dialogState.showDialog,
            pendingSyncCountAtLogoutPrompt = dialogState.pendingCountAtPrompt,
            isSigningOut = dialogState.isSigningOut
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState()
    )

    fun onAction(action: ProfileAction) {
        when (action) {
            ProfileAction.EditProfile -> sendEffect(ProfileEffect.NavigateToEditProfile)
            ProfileAction.OpenWorkoutPreferences -> sendEffect(ProfileEffect.NavigateToWorkoutPreferences)
            ProfileAction.OpenSensorDiagnostics -> sendEffect(ProfileEffect.NavigateToSensorDiagnostics)
            ProfileAction.OpenSyncQueue -> sendEffect(ProfileEffect.NavigateToSyncQueue)
            ProfileAction.OpenAbout -> sendEffect(ProfileEffect.NavigateToAbout)

            is ProfileAction.ToggleStreakReminder -> {
                viewModelScope.launch {
                    preferencesDataStore?.setNotifyStreakReminder(action.enabled)
                }
            }

            is ProfileAction.ToggleRankingAlerts -> {
                viewModelScope.launch {
                    preferencesDataStore?.setNotifyRankingAlerts(action.enabled)
                }
            }

            is ProfileAction.ToggleGlobalRankingPrivacy -> {
                updateGlobalRankingPrivacy(action.isPublic)
            }

            ProfileAction.RequestLogout -> openLogoutDialog()
            ProfileAction.DismissLogoutDialog -> dismissLogoutDialog()
            ProfileAction.SyncBeforeLogout -> {
                dismissLogoutDialog()
                sendEffect(ProfileEffect.NavigateToSyncQueue)
            }

            ProfileAction.ConfirmLogout -> executeLogout()
        }
    }

    private fun updateGlobalRankingPrivacy(isPublic: Boolean) {
        val dao = userDao ?: return
        val ioDispatcher = dispatchers?.io ?: return
        viewModelScope.launch {
            withContext(ioDispatcher) {
                val uid = preferencesDataStore?.getActiveUid()
                    ?: authRepository.currentUserUid
                    ?: return@withContext
                val existing = dao.getProfile(uid) ?: return@withContext
                dao.upsertProfile(
                    existing.copy(
                        isPublicRanking = isPublic,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                runCatching {
                    firestore?.collection("users")
                        ?.document(uid)
                        ?.set(
                            mapOf(
                                "isPublicOnGlobalRanking" to isPublic,
                                "updatedAt" to Timestamp.now()
                            ),
                            SetOptions.merge()
                        )
                        ?.await()
                }
            }
        }
    }

    private fun openLogoutDialog() {
        if (logoutState.value.isSigningOut) return
        viewModelScope.launch {
            val pendingCount = authRepository.getPendingSyncCount()
            logoutState.update {
                it.copy(
                    showDialog = true,
                    pendingCountAtPrompt = pendingCount
                )
            }
        }
    }

    private fun dismissLogoutDialog() {
        if (logoutState.value.isSigningOut) return
        logoutState.update { it.copy(showDialog = false) }
    }

    private fun executeLogout() {
        if (logoutState.value.isSigningOut) return
        viewModelScope.launch {
            logoutState.update { it.copy(isSigningOut = true) }
            authRepository.signOut()
            logoutState.update { LogoutDialogState() }
            effects.send(ProfileEffect.NavigateToLogin)
        }
    }

    private fun sendEffect(effect: ProfileEffect) {
        viewModelScope.launch { effects.send(effect) }
    }
}
