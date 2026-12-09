package com.moviclub.app.core.domain.model

/** Estado resultante da resolução da sessão autenticada durante a Splash/bootstrap. */
sealed interface AuthSessionResult {
    data object Unauthenticated : AuthSessionResult
    data class AuthenticatedComplete(
        val userProfile: UserProfile,
        // Indica presença de treino RECORDING/PAUSED salvo no Room para oferta de retomada.
        val hasInterruptedWorkout: Boolean = false
    ) : AuthSessionResult
    data class NeedsOnboarding(val userProfile: UserProfile) : AuthSessionResult
    data class OfflineOrError(val message: String) : AuthSessionResult
}
