package com.moviclub.app.features.auth.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.domain.model.AuthSessionResult
import com.moviclub.app.core.sync.NetworkMonitor
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val _effects = Channel<LoginEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    fun onAction(action: LoginAction) {
        when (action) {
            LoginAction.ContinueWithGoogleClicked -> startGoogleSignIn()
            is LoginAction.GoogleIdTokenReceived -> authenticateWithFirebase(action.idToken)
            LoginAction.GoogleSignInCancelled -> onSignInCancelled()
            LoginAction.GoogleCredentialRequestAborted -> resetLoadingState()
            is LoginAction.GoogleSignInFailed -> onSignInError(action.message)
        }
    }

    private fun startGoogleSignIn() {
        if (_uiState.value.isLoading) return

        if (!networkMonitor.isCurrentlyOnline()) {
            viewModelScope.launch {
                _effects.send(
                    LoginEffect.ShowMessage("Sem conexão com a internet para login inicial.")
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, isRestoringData = false) }
            _effects.send(LoginEffect.LaunchGoogleCredentialRequest)
        }
    }

    private fun authenticateWithFirebase(idToken: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, isRestoringData = false) }

            val result = authRepository.signInWithGoogleIdToken(
                idToken = idToken,
                onRestoringExistingAccount = {
                    _uiState.update { it.copy(isRestoringData = true) }
                }
            )

            result.fold(
                onSuccess = { session ->
                    _uiState.update { it.copy(isLoading = false, isRestoringData = false) }
                    when (session) {
                        is AuthSessionResult.AuthenticatedComplete -> {
                            _effects.send(LoginEffect.NavigateToHome)
                        }

                        is AuthSessionResult.NeedsOnboarding -> {
                            _effects.send(LoginEffect.NavigateToOnboarding)
                        }

                        is AuthSessionResult.OfflineOrError -> {
                            _effects.send(LoginEffect.ShowMessage(session.message))
                        }

                        AuthSessionResult.Unauthenticated -> {
                            _effects.send(
                                LoginEffect.ShowMessage(
                                    "Não foi possível concluir o login. Tente novamente."
                                )
                            )
                        }
                    }
                },
                onFailure = { error ->
                    _uiState.update { it.copy(isLoading = false, isRestoringData = false) }
                    _effects.send(
                        LoginEffect.ShowMessage(
                            error.message ?: "Falha ao entrar com Google. Tente novamente."
                        )
                    )
                }
            )
        }
    }

    private fun onSignInCancelled() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = false, isRestoringData = false) }
            _effects.send(LoginEffect.ShowMessage("Login cancelado."))
        }
    }

    private fun resetLoadingState() {
        _uiState.update { it.copy(isLoading = false, isRestoringData = false) }
    }

    private fun onSignInError(message: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = false, isRestoringData = false) }
            _effects.send(LoginEffect.ShowMessage(message))
        }
    }
}
