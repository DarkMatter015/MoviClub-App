package com.moviclub.app.features.auth.splash

import androidx.compose.runtime.Immutable

@Immutable
data class SplashUiState(
    val isCheckingSession: Boolean = true,
    val isOfflineBlocked: Boolean = false,
    val errorMessage: String = "Conecte-se à internet para carregar seu perfil."
)

sealed interface SplashAction {
    data object Retry : SplashAction
}

sealed interface SplashEffect {
    data object NavigateToLogin : SplashEffect
    data class NavigateToHome(val hasInterruptedWorkout: Boolean = false) : SplashEffect
    data object NavigateToOnboarding : SplashEffect
}
