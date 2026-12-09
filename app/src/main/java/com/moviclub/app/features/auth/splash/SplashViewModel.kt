package com.moviclub.app.features.auth.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.domain.model.AuthSessionResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel da tela inicial responsável por resolver o destino de sessão no startup.
 *
 * Executa a resolução de sessão em paralelo com uma janela mínima de exibição da marca e
 * encaminha o usuário para Login, Onboarding, Home (com tolerância offline via perfil em cache)
 * ou tela de bloqueio caso não exista perfil local utilizável sem rede.
 */
@HiltViewModel
class SplashViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    private val _effects = Channel<SplashEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    init {
        checkSession()
    }

    fun onAction(action: SplashAction) {
        when (action) {
            SplashAction.Retry -> checkSession()
        }
    }

    /**
     * Resolve a sessão atual mantendo o tempo mínimo de branding sem somar latência extra
     * quando a checagem de rede/cache demorar mais que [SPLASH_MIN_DURATION_MS].
     */
    private fun checkSession() {
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingSession = true, isOfflineBlocked = false) }

            val sessionResult = coroutineScope {
                val brandingDelay = async { delay(SPLASH_MIN_DURATION_MS) }
                val resolved = authRepository.resolveSession()
                brandingDelay.await()
                resolved
            }

            when (sessionResult) {
                AuthSessionResult.Unauthenticated -> {
                    _uiState.update { it.copy(isCheckingSession = false) }
                    _effects.send(SplashEffect.NavigateToLogin)
                }

                is AuthSessionResult.AuthenticatedComplete -> {
                    _uiState.update { it.copy(isCheckingSession = false) }
                    _effects.send(
                        SplashEffect.NavigateToHome(
                            hasInterruptedWorkout = sessionResult.hasInterruptedWorkout
                        )
                    )
                }

                is AuthSessionResult.NeedsOnboarding -> {
                    _uiState.update { it.copy(isCheckingSession = false) }
                    _effects.send(SplashEffect.NavigateToOnboarding)
                }

                // Acontece quando há usuário Firebase autenticado, mas sem perfil completo em
                // cache local e sem conexão para buscá-lo no Firestore; exibe retry manual.
                is AuthSessionResult.OfflineOrError -> {
                    _uiState.update {
                        it.copy(
                            isCheckingSession = false,
                            isOfflineBlocked = true,
                            errorMessage = sessionResult.message
                        )
                    }
                }
            }
        }
    }

    private companion object {
        const val SPLASH_MIN_DURATION_MS = 1200L
    }
}
