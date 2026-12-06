package com.moviclub.app.features.profile

import androidx.compose.runtime.Immutable
import com.moviclub.app.core.domain.model.League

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
    val showSignOutDialog: Boolean = false,
    val pendingSyncCountAtSignOutPrompt: Int = 0,
    val isSigningOut: Boolean = false
)

sealed interface ProfileAction {
    data object SignOutClicked : ProfileAction
    data object DismissSignOutDialog : ProfileAction
    data object ConfirmSignOut : ProfileAction
}

sealed interface ProfileEffect {
    data object NavigateToLogin : ProfileEffect
}
