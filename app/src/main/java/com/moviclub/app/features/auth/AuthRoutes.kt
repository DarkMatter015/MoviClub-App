package com.moviclub.app.features.auth

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.moviclub.app.core.data.remote.GoogleAuthClient
import com.moviclub.app.core.data.remote.GoogleCredentialResult
import com.moviclub.app.features.auth.login.LoginAction
import com.moviclub.app.features.auth.login.LoginEffect
import com.moviclub.app.features.auth.login.LoginView
import com.moviclub.app.features.auth.login.LoginViewModel
import com.moviclub.app.features.auth.onboarding.OnboardingAction
import com.moviclub.app.features.auth.onboarding.OnboardingEffect
import com.moviclub.app.features.auth.onboarding.OnboardingStep
import com.moviclub.app.features.auth.onboarding.OnboardingView
import com.moviclub.app.features.auth.onboarding.OnboardingViewModel
import com.moviclub.app.features.auth.onboarding.PermissionStatus
import com.moviclub.app.features.auth.splash.SplashEffect
import com.moviclub.app.features.auth.splash.SplashView
import com.moviclub.app.features.auth.splash.SplashViewModel
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object SplashRoute

@Serializable
data object LoginRoute

@Serializable
data object OnboardingRoute

/**
 * Ponto de entrada Hilt para recuperar [GoogleAuthClient] dentro de Composables de rota
 * sem acoplá-lo diretamente ao ciclo de vida do [LoginViewModel] (já que a API do Credential
 * Manager exige um contexto de `Activity` para exibir o seletor de contas do sistema).
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface GoogleAuthEntryPoint {
    fun googleAuthClient(): GoogleAuthClient
}

/**
 * Registra o subgrafo de autenticação (Splash -> Login -> Onboarding) no `NavHost` principal.
 */
fun NavGraphBuilder.authGraph(
    onNavigateToLogin: () -> Unit,
    onNavigateToHome: () -> Unit,
    onNavigateToOnboarding: () -> Unit
) {
    composable<SplashRoute> {
        SplashScreenRoute(
            onNavigateToLogin = onNavigateToLogin,
            onNavigateToHome = onNavigateToHome,
            onNavigateToOnboarding = onNavigateToOnboarding
        )
    }

    composable<LoginRoute> {
        LoginScreenRoute(
            onNavigateToHome = onNavigateToHome,
            onNavigateToOnboarding = onNavigateToOnboarding
        )
    }

    composable<OnboardingRoute> {
        OnboardingScreenRoute(
            onNavigateToHome = onNavigateToHome
        )
    }
}

@Composable
private fun SplashScreenRoute(
    onNavigateToLogin: () -> Unit,
    onNavigateToHome: () -> Unit,
    onNavigateToOnboarding: () -> Unit,
    viewModel: SplashViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                SplashEffect.NavigateToLogin -> onNavigateToLogin()
                is SplashEffect.NavigateToHome -> onNavigateToHome()
                SplashEffect.NavigateToOnboarding -> onNavigateToOnboarding()
            }
        }
    }

    SplashView(
        uiState = uiState,
        onAction = viewModel::onAction
    )
}

@Composable
private fun LoginScreenRoute(
    onNavigateToHome: () -> Unit,
    onNavigateToOnboarding: () -> Unit,
    viewModel: LoginViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val localContext = LocalContext.current
    val activityContext = remember(localContext) { localContext.findActivity() ?: localContext }
    val googleAuthClient = remember(localContext) {
        EntryPointAccessors.fromApplication(
            localContext.applicationContext,
            GoogleAuthEntryPoint::class.java
        ).googleAuthClient()
    }

    LaunchedEffect(viewModel, activityContext) {
        viewModel.effects.collect { effect ->
            when (effect) {
                // Credential Manager precisa de uma Activity no foreground; rodamos fora do ViewModel
                // e devolvemos apenas o ID token ou o desfecho (cancelamento/erro) via Action.
                LoginEffect.LaunchGoogleCredentialRequest -> {
                    launch {
                        try {
                            when (
                                val credentialResult =
                                    googleAuthClient.requestGoogleIdToken(activityContext)
                            ) {
                                is GoogleCredentialResult.Success -> {
                                    viewModel.onAction(
                                        LoginAction.GoogleIdTokenReceived(credentialResult.idToken)
                                    )
                                }

                                GoogleCredentialResult.Cancelled -> {
                                    viewModel.onAction(LoginAction.GoogleSignInCancelled)
                                }

                                is GoogleCredentialResult.Error -> {
                                    viewModel.onAction(
                                        LoginAction.GoogleSignInFailed(credentialResult.message)
                                    )
                                }
                            }
                        } catch (e: CancellationException) {
                            // Se a composição sair de cena durante o bottom sheet do Google, garante que
                            // o botão de login não fique preso em loading antes de propagar o cancelamento.
                            viewModel.onAction(LoginAction.GoogleCredentialRequestAborted)
                            throw e
                        }
                    }
                }

                LoginEffect.NavigateToHome -> onNavigateToHome()

                LoginEffect.NavigateToOnboarding -> onNavigateToOnboarding()

                is LoginEffect.ShowMessage -> {
                    launch {
                        snackbarHostState.showSnackbar(effect.message)
                    }
                }
            }
        }
    }

    LoginView(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction
    )
}

@Composable
private fun OnboardingScreenRoute(
    onNavigateToHome: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onAction(OnboardingAction.PermissionsUpdated(context.readPermissionStatus()))
        viewModel.onAction(OnboardingAction.PermissionFlowFinished)
    }

    // Mantém o estado das permissões sincronizado caso o usuário já tenha concedido antes
    // ou volte da tela de configurações do sistema.
    LaunchedEffect(context) {
        viewModel.onAction(OnboardingAction.PermissionsUpdated(context.readPermissionStatus()))
    }

    // Intercepta o botão voltar do sistema para navegar entre as etapas do onboarding
    // em vez de sair do fluxo, bloqueando apenas durante o envio final.
    BackHandler(enabled = uiState.currentStep != OnboardingStep.IDENTITY && !uiState.isSubmitting) {
        viewModel.onAction(OnboardingAction.PreviousStepClicked)
    }

    LaunchedEffect(viewModel, context) {
        viewModel.effects.collect { effect ->
            when (effect) {
                OnboardingEffect.RequestRuntimePermissions -> {
                    val missingPermissions = onboardingRuntimePermissions()
                        .filterNot { context.isPermissionGranted(it) }
                    if (missingPermissions.isEmpty()) {
                        // Todas as permissões já estão ativas: evita abrir o prompt e finaliza direto.
                        viewModel.onAction(
                            OnboardingAction.PermissionsUpdated(context.readPermissionStatus())
                        )
                        viewModel.onAction(OnboardingAction.PermissionFlowFinished)
                    } else {
                        permissionLauncher.launch(missingPermissions.toTypedArray())
                    }
                }

                OnboardingEffect.NavigateToHome -> onNavigateToHome()

                is OnboardingEffect.ShowMessage -> {
                    launch {
                        snackbarHostState.showSnackbar(effect.message)
                    }
                }
            }
        }
    }

    OnboardingView(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction
    )
}

private fun onboardingRuntimePermissions(): List<String> = buildList {
    add(Manifest.permission.ACTIVITY_RECOGNITION)
    add(Manifest.permission.ACCESS_FINE_LOCATION)
    add(Manifest.permission.ACCESS_COARSE_LOCATION)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.POST_NOTIFICATIONS)
    }
}

private fun Context.readPermissionStatus(): PermissionStatus {
    val notificationsGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        isPermissionGranted(Manifest.permission.POST_NOTIFICATIONS)
    } else {
        true
    }
    return PermissionStatus(
        activityRecognitionGranted = isPermissionGranted(Manifest.permission.ACTIVITY_RECOGNITION),
        locationGranted = isPermissionGranted(Manifest.permission.ACCESS_FINE_LOCATION) ||
            isPermissionGranted(Manifest.permission.ACCESS_COARSE_LOCATION),
        notificationsGranted = notificationsGranted
    )
}

private fun Context.isPermissionGranted(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

/**
 * Desembrulha `ContextWrapper` (ex.: contextos do Hilt/Theme) até alcançar a `Activity` real
 * exigida pelo Credential Manager.
 */
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
