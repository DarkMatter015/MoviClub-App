package com.moviclub.app.features.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.local.prefs.UserPreferencesDataStore
import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.data.repository.UserRepository
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.ThemeMode
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.sync.NotificationScheduler
import com.moviclub.app.core.sync.SyncScheduler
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

/**
 * ViewModel principal da aba Perfil.
 *
 * Centraliza preferências locais (tema, notificações e reagendamento no WorkManager via
 * [NotificationScheduler]), alternância de visibilidade no Ranking Global e o fluxo seguro
 * de sign-out com verificação de treinos pendentes de sincronização.
 *
 * O construtor `internal` recebe lambdas para facilitar testes unitários sem depender
 * diretamente de `DataStore` e `WorkManager`.
 */
@HiltViewModel
class ProfileViewModel internal constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val networkMonitor: NetworkMonitor,
    private val notificationScheduler: NotificationScheduler,
    private val saveThemeMode: suspend (ThemeMode) -> Unit = {},
    private val saveNotifySocialAlerts: suspend (Boolean) -> Unit = {},
    private val enqueueSyncBeforeSignOut: () -> Unit = {}
) : ViewModel() {

    @Inject
    constructor(
        authRepository: AuthRepository,
        userRepository: UserRepository,
        networkMonitor: NetworkMonitor,
        notificationScheduler: NotificationScheduler,
        preferencesDataStore: UserPreferencesDataStore,
        syncScheduler: SyncScheduler
    ) : this(
        authRepository = authRepository,
        userRepository = userRepository,
        networkMonitor = networkMonitor,
        notificationScheduler = notificationScheduler,
        saveThemeMode = preferencesDataStore::setThemeMode,
        saveNotifySocialAlerts = preferencesDataStore::setNotifySocialAlerts,
        enqueueSyncBeforeSignOut = syncScheduler::enqueueImmediateWorkoutSync
    )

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
            themeMode = preferences.themeMode,
            notifyStreakReminder = preferences.notifyStreakReminder,
            streakReminderHour = preferences.streakReminderHour,
            streakReminderMinute = preferences.streakReminderMinute,
            isReminderTimeExpanded = transient.isReminderTimeExpanded && preferences.notifyStreakReminder,
            notifyRankingAlerts = preferences.notifyRankingAlerts,
            notifySocialAlerts = preferences.notifySocialAlerts,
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
            is ProfileAction.ToggleSocialAlerts -> updateSocialAlerts(action.enabled)
            is ProfileAction.SelectThemeMode -> updateThemeMode(action.mode)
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
            // Lê o snapshot consolidado após persistir no DataStore para reagendar o WorkManager
            // com as flags atuais de lembrete diário e alertas de ranking.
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

    private fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            saveThemeMode(mode)
        }
    }

    private fun updateSocialAlerts(enabled: Boolean) {
        viewModelScope.launch {
            saveNotifySocialAlerts(enabled)
        }
    }

    private fun updateGlobalRankingVisibility(isPublic: Boolean) {
        // Evita múltiplas chamadas concorrentes ao toggle enquanto a atualização remota está em curso.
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
            // Consulta o Room no instante do clique para alertar se há treinos locais ainda não enviados.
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
        if (!networkMonitor.isCurrentlyOnline()) {
            sendEffect(
                ProfileEffect.ShowMessage(
                    "Sem conexão com a internet. Conecte-se para sincronizar seus treinos antes de sair."
                )
            )
            return
        }
        enqueueSyncBeforeSignOut()
        sendEffect(
            ProfileEffect.ShowMessage(
                "Sincronização iniciada. Aguarde a conclusão antes de sair."
            )
        )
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
            // Reseta o estado transitório local antes de navegar para evitar reabrir o diálogo se voltar.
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
