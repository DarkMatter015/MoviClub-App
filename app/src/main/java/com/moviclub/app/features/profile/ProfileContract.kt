package com.moviclub.app.features.profile

import androidx.compose.runtime.Immutable
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.ThemeMode
import java.util.Locale

@Immutable
data class ProfileUiState(
    val displayName: String = "Atleta MoviClub",
    val username: String = "",
    val photoUrl: String? = null,
    val profileScore: Int = 0,
    val totalWorkouts: Int = 0,
    val bestStreak: Int = 0,
    val currentLeague: League = League.BRONZE,
    val pendingSyncCount: Int = 0,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val notifyStreakReminder: Boolean = true,
    val streakReminderHour: Int = GameRules.STREAK_REMINDER_TARGET_HOUR,
    val streakReminderMinute: Int = 0,
    val isReminderTimeExpanded: Boolean = false,
    val notifyRankingAlerts: Boolean = true,
    val notifySocialAlerts: Boolean = true,
    val isPublicOnGlobalRanking: Boolean = true,
    val isUpdatingPrivacy: Boolean = false,
    val isOnline: Boolean = true,
    val showSignOutDialog: Boolean = false,
    val pendingSyncCountAtSignOutPrompt: Int = 0,
    val isSigningOut: Boolean = false
) {
    val formattedReminderTime: String
        get() = String.format(Locale.US, "%02d:%02d", streakReminderHour, streakReminderMinute)
}

sealed interface ProfileAction {
    data object EditProfileClicked : ProfileAction
    data object WorkoutPreferencesClicked : ProfileAction
    data object SensorDiagnosticsClicked : ProfileAction
    data object SyncQueueClicked : ProfileAction
    data object AboutClicked : ProfileAction
    data class ToggleStreakReminder(val enabled: Boolean) : ProfileAction
    data object ReminderTimeClicked : ProfileAction
    data object CollapseReminderTimePicker : ProfileAction
    data class ConfirmReminderTime(val hour: Int, val minute: Int) : ProfileAction
    data class ToggleRankingAlerts(val enabled: Boolean) : ProfileAction
    data class ToggleSocialAlerts(val enabled: Boolean) : ProfileAction
    data class SelectThemeMode(val mode: ThemeMode) : ProfileAction
    data class ToggleGlobalRankingVisibility(val isPublic: Boolean) : ProfileAction
    data object NotificationPermissionDenied : ProfileAction
    data object SignOutClicked : ProfileAction
    data object SyncBeforeSignOutClicked : ProfileAction
    data object DismissSignOutDialog : ProfileAction
    data object ConfirmSignOut : ProfileAction
}

sealed interface ProfileEffect {
    data object NavigateToEditProfile : ProfileEffect
    data object NavigateToWorkoutPreferences : ProfileEffect
    data object NavigateToSensorDiagnostics : ProfileEffect
    data object NavigateToSyncQueue : ProfileEffect
    data object NavigateToAbout : ProfileEffect
    data object NavigateToLogin : ProfileEffect
    data class ShowMessage(val message: String) : ProfileEffect
}
