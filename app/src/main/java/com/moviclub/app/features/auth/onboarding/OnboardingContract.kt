package com.moviclub.app.features.auth.onboarding

import androidx.compose.runtime.Immutable
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.WeeklyGoalType

/** Etapas ordenadas do fluxo inicial de onboarding. */
enum class OnboardingStep(val index: Int, val title: String) {
    IDENTITY(0, "Identidade"),
    WEEKLY_GOAL(1, "Meta Semanal"),
    PERMISSIONS(2, "Permissões")
}

/** Estado da verificação remota de unicidade do `@username`. */
sealed interface UsernameAvailability {
    data object Idle : UsernameAvailability
    data object InvalidFormat : UsernameAvailability
    data object Checking : UsernameAvailability
    data object Available : UsernameAvailability
    data object Taken : UsernameAvailability
    data object Offline : UsernameAvailability
    data class Error(val message: String) : UsernameAvailability
}

@Immutable
data class PermissionStatus(
    val activityRecognitionGranted: Boolean = false,
    val locationGranted: Boolean = false,
    val notificationsGranted: Boolean = true
)

@Immutable
data class OnboardingUiState(
    val currentStep: OnboardingStep = OnboardingStep.IDENTITY,
    val displayName: String = "",
    val photoUrl: String? = null,
    val username: String = "",
    val usernameAvailability: UsernameAvailability = UsernameAvailability.Idle,
    val weeklyGoalType: WeeklyGoalType = WeeklyGoalType.WORKOUTS_COUNT,
    val weeklyGoalTarget: Int = GameRules.DEFAULT_WEEKLY_WORKOUTS_TARGET,
    val permissionStatus: PermissionStatus = PermissionStatus(),
    val isOnline: Boolean = true,
    val isSubmitting: Boolean = false
) {
    val isDisplayNameValid: Boolean
        get() = displayName.trim().length in
            GameRules.DISPLAY_NAME_MIN_LENGTH..GameRules.DISPLAY_NAME_MAX_LENGTH

    val canAdvanceFromIdentity: Boolean
        get() = isOnline &&
            isDisplayNameValid &&
            usernameAvailability == UsernameAvailability.Available &&
            !isSubmitting
}

sealed interface OnboardingAction {
    data class DisplayNameChanged(val value: String) : OnboardingAction
    data class UsernameChanged(val value: String) : OnboardingAction
    data object RetryUsernameCheck : OnboardingAction
    data class WeeklyGoalTypeSelected(val type: WeeklyGoalType) : OnboardingAction
    data class WeeklyGoalTargetSelected(val target: Int) : OnboardingAction
    data class PermissionsUpdated(val status: PermissionStatus) : OnboardingAction
    data object NextStepClicked : OnboardingAction
    data object PreviousStepClicked : OnboardingAction
    data object AllowAndFinishClicked : OnboardingAction
    data object ConfigureLaterClicked : OnboardingAction
    data object PermissionFlowFinished : OnboardingAction
}

sealed interface OnboardingEffect {
    data object RequestRuntimePermissions : OnboardingEffect
    data object NavigateToHome : OnboardingEffect
    data class ShowMessage(val message: String) : OnboardingEffect
}
