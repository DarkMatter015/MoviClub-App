package com.moviclub.app.core.domain.model

sealed interface AuthSessionResult {
    data object Unauthenticated : AuthSessionResult
    data class AuthenticatedComplete(
        val userProfile: UserProfile,
        val hasInterruptedWorkout: Boolean = false
    ) : AuthSessionResult
    data class NeedsOnboarding(val userProfile: UserProfile) : AuthSessionResult
    data class OfflineOrError(val message: String) : AuthSessionResult
}
