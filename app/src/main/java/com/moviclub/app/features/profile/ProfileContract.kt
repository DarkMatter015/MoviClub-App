package com.moviclub.app.features.profile

import androidx.compose.runtime.Immutable
import com.moviclub.app.core.domain.model.League

@Immutable
data class ProfileUiState(
    val displayName: String = "Atleta MoviClub",
    val username: String = "",
    val photoUrl: String? = null,
    /** Nota contínua de 0 a 100 baseada nos últimos 30 dias. */
    val profileScore: Int = 0,
    val bestStreakDays: Int = 0,
    val totalWorkouts: Int = 0,
    val currentLeague: League = League.BRONZE,
    /** Quantidade de treinos PENDING ou FAILED no Room. */
    val pendingSyncCount: Int = 0,
    val streakReminderEnabled: Boolean = true,
    val rankingAlertsEnabled: Boolean = true,
    val isPublicOnGlobalRanking: Boolean = true,
    /** Controla a exibição do alerta/confirmação ao tocar em "Sair da Conta". */
    val showLogoutDialog: Boolean = false,
    val pendingSyncCountAtLogoutPrompt: Int = 0,
    val isSigningOut: Boolean = false
) {
    val hasPendingWorkouts: Boolean
        get() = pendingSyncCount > 0
}

sealed interface ProfileAction {
    data object EditProfile : ProfileAction
    data object OpenWorkoutPreferences : ProfileAction
    data object OpenSensorDiagnostics : ProfileAction
    data object OpenSyncQueue : ProfileAction
    data class ToggleStreakReminder(val enabled: Boolean) : ProfileAction
    data class ToggleRankingAlerts(val enabled: Boolean) : ProfileAction
    data class ToggleGlobalRankingPrivacy(val isPublic: Boolean) : ProfileAction
    data object OpenAbout : ProfileAction
    data object RequestLogout : ProfileAction
    data object DismissLogoutDialog : ProfileAction
    data object SyncBeforeLogout : ProfileAction
    data object ConfirmLogout : ProfileAction
}

sealed interface ProfileEffect {
    data object NavigateToEditProfile : ProfileEffect
    data object NavigateToWorkoutPreferences : ProfileEffect
    data object NavigateToSensorDiagnostics : ProfileEffect
    data object NavigateToSyncQueue : ProfileEffect
    data object NavigateToAbout : ProfileEffect
    data object NavigateToLogin : ProfileEffect
}
