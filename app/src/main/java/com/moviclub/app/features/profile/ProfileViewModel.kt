package com.moviclub.app.features.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
/**
 * ViewModel da aba Perfil (Menu e Configurações).
 *
 * [pendingSyncCountFlow] observa a quantidade de treinos PENDING no Room.
 * Enquanto o WorkoutDao/UserRepository não está integrado nesta branch, usa valor padrão 0;
 * ao integrar o banco, injete `workoutDao.observePendingSyncCount()`.
 */
class ProfileViewModel(
    initialProfile: ProfileUiState = ProfileUiState(),
    pendingSyncCountFlow: Flow<Int> = flowOf(initialProfile.pendingSyncCount)
) : ViewModel() {
    private val localState = MutableStateFlow(initialProfile)
    private val effects = Channel<ProfileEffect>(Channel.BUFFERED)
    val effect: Flow<ProfileEffect> = effects.receiveAsFlow()
    val uiState: StateFlow<ProfileUiState> = combine(
        localState,
        pendingSyncCountFlow
    ) { state, pendingCount ->
        state.copy(
            profileScore = state.profileScore.coerceIn(0, 100),
            pendingSyncCount = pendingCount.coerceAtLeast(0)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = initialProfile
    )
    fun onAction(action: ProfileAction) {
        when (action) {
            ProfileAction.EditProfile -> sendEffect(ProfileEffect.NavigateToEditProfile)
            ProfileAction.OpenWorkoutPreferences -> sendEffect(ProfileEffect.NavigateToWorkoutPreferences)
            ProfileAction.OpenSensorDiagnostics -> sendEffect(ProfileEffect.NavigateToSensorDiagnostics)
            ProfileAction.OpenSyncQueue -> sendEffect(ProfileEffect.NavigateToSyncQueue)
            ProfileAction.OpenAbout -> sendEffect(ProfileEffect.NavigateToAbout)
            is ProfileAction.ToggleStreakReminder -> {
                localState.update { it.copy(streakReminderEnabled = action.enabled) }
                // TODO: persistir chave "notify_streak_reminder" no Preferences DataStore.
            }
            is ProfileAction.ToggleRankingAlerts -> {
                localState.update { it.copy(rankingAlertsEnabled = action.enabled) }
                // TODO: persistir chave "notify_ranking_alerts" no Preferences DataStore.
            }
            is ProfileAction.ToggleGlobalRankingPrivacy -> {
                localState.update { it.copy(isPublicOnGlobalRanking = action.isPublic) }
                // TODO: persistir is_public_ranking no Room e users/{uid} no Firestore.
            }
            ProfileAction.RequestLogout -> {
                // Regra de segurança: abre o diálogo verificando `pendingSyncCount` antes de desconectar.
                localState.update { it.copy(showLogoutDialog = true) }
            }
            ProfileAction.DismissLogoutDialog -> {
                localState.update { it.copy(showLogoutDialog = false) }
            }
            ProfileAction.SyncBeforeLogout -> {
                localState.update { it.copy(showLogoutDialog = false) }
                sendEffect(ProfileEffect.NavigateToSyncQueue)
            }
            ProfileAction.ConfirmLogout -> {
                localState.update { it.copy(showLogoutDialog = false) }
                // TODO: desconectar do FirebaseAuth e limpar dados locais antes de voltar ao login.
                sendEffect(ProfileEffect.PerformLogout)
            }
        }
    }
    fun updateIdentity(displayName: String, username: String) {
        localState.update { it.copy(displayName = displayName, username = username) }
    }

    private fun sendEffect(effect: ProfileEffect) {
        viewModelScope.launch { effects.send(effect) }
    }
}