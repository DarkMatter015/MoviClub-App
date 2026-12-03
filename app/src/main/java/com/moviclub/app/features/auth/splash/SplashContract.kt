package com.moviclub.app.features.auth.splash

import androidx.compose.runtime.Immutable

@Immutable
data class SplashUiState(
    val isCheckingSession: Boolean = true,
    val isOfflineBlocked: Boolean = false
)

sealed interface SplashAction {
    data object Retry : SplashAction
}

sealed interface SplashEffect {
    data object NavigateToLogin : SplashEffect
    data object NavigateToHome : SplashEffect
    data object NavigateToOnboarding : SplashEffect
}
