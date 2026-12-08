package com.moviclub.app.features.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.data.repository.UserRepository
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.sync.NotificationScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val networkMonitor: NetworkMonitor,
    private val notificationScheduler: NotificationScheduler
) : ViewModel() {

    private data class ProfileLocalState(
        val showSignOutDialog: Boolean = false,
        val pendingCountAtPrompt: Int = 0,
        val isSigningOut: Boolean = false,
        val isUpdatingPrivacy: Boolean = false,
        val isReminderTimeExpanded: Boolean = false
    )

    private val localState = MutableStateFlow(ProfileLocalState())

    private val _effects = Channel<ProfileEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    val uiState: StateFlow<ProfileUiState> = combine(
        userRepository.observeCurrentUserProfile(),
        authRepository.observePendingSyncCount(),
        userRepository.observeUserPreferences(),
        networkMonitor.isOnline,
        localState
    ) { profile, pendingCount, preferences, isOnline, transient ->
        ProfileUiState(
            displayName = profile?.displayName?.ifBlank { "Atleta MoviClub" } ?: "Atleta MoviClub",
            username = profile?.username.orEmpty(),
            photoUrl = profile?.photoUrl,
            profileScore = profile?.profileScore ?: 0,
            totalWorkouts = profile?.totalWorkouts ?: 0,
            bestStreak = profile?.bestStreak ?: 0,
            currentLeague = profile?.currentLeague ?: League.BRONZE,
            pendingSyncCount = pendingCount,
            notifyStreakReminder = preferences.notifyStreakReminder,
            streakReminderHour = preferences.streakReminderHour,
            streakReminderMinute = preferences.streakReminderMinute,
            isReminderTimeExpanded = transient.isReminderTimeExpanded && preferences.notifyStreakReminder,
            notifyRankingAlerts = preferences.notifyRankingAlerts,
            isPublicOnGlobalRanking = profile?.isPublicOnGlobalRanking ?: true,
            isUpdatingPrivacy = transient.isUpdatingPrivacy,
            isOnline = isOnline,
            showSignOutDialog = transient.showSignOutDialog,
            pendingSyncCountAtSignOutPrompt = transient.pendingCountAtPrompt,
            isSigningOut = transient.isSigningOut
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState()
    )

    fun onAction(action: ProfileAction) {
        when (action) {
            ProfileAction.EditProfileClicked -> sendEffect(ProfileEffect.NavigateToEditProfile)
            ProfileAction.WorkoutPreferencesClicked -> sendEffect(ProfileEffect.NavigateToWorkoutPreferences)
            ProfileAction.SensorDiagnosticsClicked -> sendEffect(ProfileEffect.NavigateToSensorDiagnostics)
            ProfileAction.SyncQueueClicked -> sendEffect(ProfileEffect.NavigateToSyncQueue)
            ProfileAction.AboutClicked -> sendEffect(ProfileEffect.NavigateToAbout)
            is ProfileAction.ToggleStreakReminder -> updateStreakReminder(action.enabled)
            ProfileAction.ReminderTimeClicked -> localState.update {
                it.copy(isReminderTimeExpanded = !it.isReminderTimeExpanded)
            }
            ProfileAction.CollapseReminderTimePicker -> localState.update {
                it.copy(isReminderTimeExpanded = false)
            }
            is ProfileAction.ConfirmReminderTime -> updateReminderTime(action.hour, action.minute)
            is ProfileAction.ToggleRankingAlerts -> updateRankingAlerts(action.enabled)
            is ProfileAction.ToggleGlobalRankingVisibility -> updateGlobalRankingVisibility(action.isPublic)
            ProfileAction.NotificationPermissionDenied -> sendEffect(
                ProfileEffect.ShowMessage(
                    "Permissão de notificações negada. Ative nas configurações do aparelho para receber lembretes."
                )
            )
            ProfileAction.SignOutClicked -> openSignOutConfirmation()
            ProfileAction.SyncBeforeSignOutClicked -> openSyncBeforeSignOut()
            ProfileAction.DismissSignOutDialog -> dismissSignOutDialog()
            ProfileAction.ConfirmSignOut -> executeSignOut()
        }
    }

    private fun updateStreakReminder(enabled: Boolean) {
        if (!enabled) {
            localState.update { it.copy(isReminderTimeExpanded = false) }
        }
        viewModelScope.launch {
            userRepository.setNotifyStreakReminder(enabled)
            val prefs = userRepository.observeUserPreferences().first()
            notificationScheduler.syncDailyReminderSchedule(
                streakReminderEnabled = prefs.notifyStreakReminder,
                rankingAlertsEnabled = prefs.notifyRankingAlerts,
                reminderHour = prefs.streakReminderHour,
                reminderMinute = prefs.streakReminderMinute,
                replaceExisting = true
            )
        }
    }

    private fun updateReminderTime(hour: Int, minute: Int) {
        val clampedHour = hour.coerceIn(0, 23)
        val clampedMinute = minute.coerceIn(0, 59)
        localState.update { it.copy(isReminderTimeExpanded = false) }
        viewModelScope.launch {
            userRepository.setStreakReminderTime(clampedHour, clampedMinute)
            val prefs = userRepository.observeUserPreferences().first()
            notificationScheduler.syncDailyReminderSchedule(
                streakReminderEnabled = prefs.notifyStreakReminder,
                rankingAlertsEnabled = prefs.notifyRankingAlerts,
                reminderHour = prefs.streakReminderHour,
                reminderMinute = prefs.streakReminderMinute,
                replaceExisting = true
            )
            val formatted = String.format(Locale.US, "%02d:%02d", clampedHour, clampedMinute)
            _effects.send(
                ProfileEffect.ShowMessage("Horário do lembrete diário atualizado para $formatted.")
            )
        }
    }

    private fun updateRankingAlerts(enabled: Boolean) {
        viewModelScope.launch {
            userRepository.setNotifyRankingAlerts(enabled)
            val prefs = userRepository.observeUserPreferences().first()
            notificationScheduler.syncDailyReminderSchedule(
                streakReminderEnabled = prefs.notifyStreakReminder,
                rankingAlertsEnabled = prefs.notifyRankingAlerts,
                reminderHour = prefs.streakReminderHour,
                reminderMinute = prefs.streakReminderMinute,
                replaceExisting = true
            )
        }
    }

    private fun updateGlobalRankingVisibility(isPublic: Boolean) {
        if (localState.value.isUpdatingPrivacy) return
        viewModelScope.launch {
            localState.update { it.copy(isUpdatingPrivacy = true) }
            val result = userRepository.updateGlobalRankingVisibility(isPublic)
            localState.update { it.copy(isUpdatingPrivacy = false) }
            result.fold(
                onSuccess = { visible ->
                    val message = if (visible) {
                        "Seu perfil agora aparece no Ranking Global."
                    } else {
                        "Seu perfil foi ocultado do Ranking Global."
                    }
                    _effects.send(ProfileEffect.ShowMessage(message))
                },
                onFailure = { error ->
                    _effects.send(
                        ProfileEffect.ShowMessage(
                            error.message
                                ?: "Não foi possível atualizar sua visibilidade no Ranking Global."
                        )
                    )
                }
            )
        }
    }

    private fun openSignOutConfirmation() {
        if (localState.value.isSigningOut) return
        viewModelScope.launch {
            val pendingCount = authRepository.getPendingSyncCount()
            localState.update {
                it.copy(
                    showSignOutDialog = true,
                    pendingCountAtPrompt = pendingCount
                )
            }
        }
    }

    private fun openSyncBeforeSignOut() {
        if (localState.value.isSigningOut) return
        localState.update { it.copy(showSignOutDialog = false) }
        sendEffect(ProfileEffect.NavigateToSyncQueue)
    }

    private fun dismissSignOutDialog() {
        if (localState.value.isSigningOut) return
        localState.update { it.copy(showSignOutDialog = false) }
    }

    private fun executeSignOut() {
        if (localState.value.isSigningOut) return
        viewModelScope.launch {
            localState.update { it.copy(isSigningOut = true) }
            authRepository.signOut()
            localState.update { ProfileLocalState() }
            _effects.send(ProfileEffect.NavigateToLogin)
        }
    }

    private fun sendEffect(effect: ProfileEffect) {
        viewModelScope.launch {
            _effects.send(effect)
        }
    }
}
