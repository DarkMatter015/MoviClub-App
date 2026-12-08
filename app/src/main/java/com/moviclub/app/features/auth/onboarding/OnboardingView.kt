package com.moviclub.app.features.auth.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.auth.onboarding.components.OnboardingGoalStep
import com.moviclub.app.features.auth.onboarding.components.OnboardingIdentityStep
import com.moviclub.app.features.auth.onboarding.components.OnboardingPermissionsStep
import com.moviclub.app.features.auth.onboarding.components.OnboardingStepperHeader

@Composable
fun OnboardingView(
    uiState: OnboardingUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (OnboardingAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                OnboardingStepperHeader(
                    currentStep = uiState.currentStep,
                    canGoBack = uiState.currentStep != OnboardingStep.IDENTITY && !uiState.isSubmitting,
                    onBackClick = { onAction(OnboardingAction.PreviousStepClicked) }
                )

                when (uiState.currentStep) {
                    OnboardingStep.IDENTITY -> {
                        OnboardingIdentityStep(
                            displayName = uiState.displayName,
                            photoUrl = uiState.photoUrl,
                            username = uiState.username,
                            usernameAvailability = uiState.usernameAvailability,
                            isOnline = uiState.isOnline,
                            isDisplayNameValid = uiState.isDisplayNameValid,
                            onDisplayNameChange = { onAction(OnboardingAction.DisplayNameChanged(it)) },
                            onUsernameChange = { onAction(OnboardingAction.UsernameChanged(it)) },
                            onRetryUsernameCheck = { onAction(OnboardingAction.RetryUsernameCheck) }
                        )
                    }

                    OnboardingStep.WEEKLY_GOAL -> {
                        OnboardingGoalStep(
                            selectedType = uiState.weeklyGoalType,
                            selectedTarget = uiState.weeklyGoalTarget,
                            onTypeSelected = { onAction(OnboardingAction.WeeklyGoalTypeSelected(it)) },
                            onTargetSelected = { onAction(OnboardingAction.WeeklyGoalTargetSelected(it)) }
                        )
                    }

                    OnboardingStep.PERMISSIONS -> {
                        OnboardingPermissionsStep(
                            permissionStatus = uiState.permissionStatus
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val primaryButtonEnabled = when (uiState.currentStep) {
                    OnboardingStep.IDENTITY -> uiState.canAdvanceFromIdentity
                    OnboardingStep.WEEKLY_GOAL -> !uiState.isSubmitting
                    OnboardingStep.PERMISSIONS -> !uiState.isSubmitting
                }

                val primaryButtonLabel = when (uiState.currentStep) {
                    OnboardingStep.IDENTITY -> "Continuar"
                    OnboardingStep.WEEKLY_GOAL -> "Continuar"
                    OnboardingStep.PERMISSIONS -> "Permitir e Começar"
                }

                Button(
                    onClick = {
                        when (uiState.currentStep) {
                            OnboardingStep.IDENTITY,
                            OnboardingStep.WEEKLY_GOAL -> onAction(OnboardingAction.NextStepClicked)
                            OnboardingStep.PERMISSIONS -> onAction(OnboardingAction.AllowAndFinishClicked)
                        }
                    },
                    enabled = primaryButtonEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    if (uiState.isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.4.dp,
                            color = MaterialTheme.colorScheme.onSecondary
                        )
                    } else {
                        Text(
                            text = primaryButtonLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (uiState.currentStep == OnboardingStep.PERMISSIONS) {
                    TextButton(
                        onClick = { onAction(OnboardingAction.ConfigureLaterClicked) },
                        enabled = !uiState.isSubmitting
                    ) {
                        Text(
                            text = "Configurar depois",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingIdentityPreview() {
    MoviClubTheme {
        OnboardingView(
            uiState = OnboardingUiState(
                currentStep = OnboardingStep.IDENTITY,
                displayName = "Lucas Silva",
                username = "lucas_run",
                usernameAvailability = UsernameAvailability.Available
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onAction = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingGoalPreview() {
    MoviClubTheme {
        OnboardingView(
            uiState = OnboardingUiState(currentStep = OnboardingStep.WEEKLY_GOAL),
            snackbarHostState = remember { SnackbarHostState() },
            onAction = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingPermissionsPreview() {
    MoviClubTheme {
        OnboardingView(
            uiState = OnboardingUiState(currentStep = OnboardingStep.PERMISSIONS),
            snackbarHostState = remember { SnackbarHostState() },
            onAction = {}
        )
    }
}
