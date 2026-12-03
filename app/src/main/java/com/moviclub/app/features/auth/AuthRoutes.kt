package com.moviclub.app.features.auth

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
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
import com.moviclub.app.features.auth.splash.SplashEffect
import com.moviclub.app.features.auth.splash.SplashView
import com.moviclub.app.features.auth.splash.SplashViewModel
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object SplashRoute

@Serializable
data object LoginRoute

@EntryPoint
@InstallIn(SingletonComponent::class)
interface GoogleAuthEntryPoint {
    fun googleAuthClient(): GoogleAuthClient
}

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
                SplashEffect.NavigateToHome -> onNavigateToHome()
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
    val activityContext = LocalContext.current
    val googleAuthClient = remember(activityContext) {
        EntryPointAccessors.fromApplication(
            activityContext.applicationContext,
            GoogleAuthEntryPoint::class.java
        ).googleAuthClient()
    }

    LaunchedEffect(viewModel, activityContext) {
        viewModel.effects.collect { effect ->
            when (effect) {
                LoginEffect.LaunchGoogleCredentialRequest -> {
                    launch {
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
