package com.moviclub.app.features.auth.login

import androidx.compose.runtime.Immutable

@Immutable
data class LoginUiState(
    val isLoading: Boolean = false,
    val isRestoringData: Boolean = false
)

sealed interface LoginAction {
    data object ContinueWithGoogleClicked : LoginAction
    data class GoogleIdTokenReceived(val idToken: String) : LoginAction
    data object GoogleSignInCancelled : LoginAction
    data object GoogleCredentialRequestAborted : LoginAction
    data class GoogleSignInFailed(val message: String) : LoginAction
}

sealed interface LoginEffect {
    data object LaunchGoogleCredentialRequest : LoginEffect
    data object NavigateToHome : LoginEffect
    data object NavigateToOnboarding : LoginEffect
    data class ShowMessage(val message: String) : LoginEffect
}
