package com.moviclub.app.features.auth.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.data.repository.UsernameAlreadyTakenException
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.sync.NetworkMonitor
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel do fluxo guiado de onboarding em 3 etapas:
 * 1. Identidade (nome de exibição e reserva de `@username` único no Firestore),
 * 2. Meta semanal (frequência de treinos ou volume de pontos),
 * 3. Permissões de sensores e notificações (com opção de configurar depois).
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        OnboardingUiState(isOnline = networkMonitor.isCurrentlyOnline())
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private val _effects = Channel<OnboardingEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var usernameCheckJob: Job? = null

    init {
        loadInitialProfile()
        observeConnectivity()
    }

    fun onAction(action: OnboardingAction) {
        when (action) {
            is OnboardingAction.DisplayNameChanged -> onDisplayNameChanged(action.value)
            is OnboardingAction.UsernameChanged -> onUsernameChanged(action.value)
            OnboardingAction.RetryUsernameCheck -> triggerUsernameCheck(_uiState.value.username, immediate = true)
            is OnboardingAction.WeeklyGoalTypeSelected -> onWeeklyGoalTypeSelected(action.type)
            is OnboardingAction.WeeklyGoalTargetSelected -> onWeeklyGoalTargetSelected(action.target)
            is OnboardingAction.PermissionsUpdated -> _uiState.update { it.copy(permissionStatus = action.status) }
            OnboardingAction.NextStepClicked -> onNextStep()
            OnboardingAction.PreviousStepClicked -> onPreviousStep()
            OnboardingAction.AllowAndFinishClicked -> onAllowAndFinish()
            OnboardingAction.ConfigureLaterClicked -> submitOnboarding()
            OnboardingAction.PermissionFlowFinished -> submitOnboarding()
        }
    }

    private fun loadInitialProfile() {
        viewModelScope.launch {
            // Pré-preenche nome/foto vindos do provedor Google e restaura rascunho caso o usuário
            // tenha saído do onboarding antes de concluir.
            val profile = authRepository.observeCurrentUserProfile().firstOrNull() ?: return@launch
            _uiState.update { state ->
                state.copy(
                    displayName = state.displayName.ifBlank { profile.displayName },
                    photoUrl = state.photoUrl ?: profile.photoUrl,
                    weeklyGoalType = profile.weeklyGoalType,
                    weeklyGoalTarget = profile.weeklyGoalTarget
                )
            }
            if (profile.username.isNotBlank() && _uiState.value.username.isBlank()) {
                onUsernameChanged(profile.username)
            }
        }
    }

    private fun observeConnectivity() {
        viewModelScope.launch {
            networkMonitor.isOnline.collect { online ->
                val wasOffline = !_uiState.value.isOnline
                _uiState.update { state ->
                    val updatedAvailability = when {
                        !online && state.username.isNotBlank() &&
                            GameRules.USERNAME_REGEX.matches(state.username) ->
                            UsernameAvailability.Offline
                        else -> state.usernameAvailability
                    }
                    state.copy(isOnline = online, usernameAvailability = updatedAvailability)
                }
                // Revalida automaticamente o @username assim que a conexão retorna após queda.
                if (online && wasOffline && GameRules.USERNAME_REGEX.matches(_uiState.value.username)) {
                    triggerUsernameCheck(_uiState.value.username, immediate = true)
                }
            }
        }
    }

    private fun onDisplayNameChanged(rawValue: String) {
        val trimmed = rawValue.take(GameRules.DISPLAY_NAME_MAX_LENGTH)
        _uiState.update { it.copy(displayName = trimmed) }
    }

    private fun onUsernameChanged(rawValue: String) {
        // Normaliza na origem para manter o mesmo formato canônico exigido pelo índice `usernames/` no Firestore.
        val sanitized = rawValue
            .removePrefix("@")
            .lowercase()
            .filter { it in 'a'..'z' || it in '0'..'9' || it == '_' }
            .take(GameRules.USERNAME_MAX_LENGTH)

        _uiState.update { it.copy(username = sanitized) }
        triggerUsernameCheck(sanitized, immediate = false)
    }

    private fun triggerUsernameCheck(username: String, immediate: Boolean) {
        usernameCheckJob?.cancel()

        if (username.isBlank()) {
            _uiState.update { it.copy(usernameAvailability = UsernameAvailability.Idle) }
            return
        }

        if (!GameRules.USERNAME_REGEX.matches(username)) {
            _uiState.update { it.copy(usernameAvailability = UsernameAvailability.InvalidFormat) }
            return
        }

        if (!networkMonitor.isCurrentlyOnline()) {
            _uiState.update {
                it.copy(
                    isOnline = false,
                    usernameAvailability = UsernameAvailability.Offline
                )
            }
            return
        }

        usernameCheckJob = viewModelScope.launch {
            _uiState.update { it.copy(usernameAvailability = UsernameAvailability.Checking) }
            if (!immediate) {
                // Debounce evita consultas redundantes ao Firestore enquanto o usuário ainda digita.
                delay(USERNAME_DEBOUNCE_MS)
            }

            val result = authRepository.checkUsernameAvailability(username)
            // Descarta resposta obsoleta caso o texto tenha mudado durante a requisição de rede.
            if (_uiState.value.username != username) return@launch

            result.fold(
                onSuccess = { available ->
                    _uiState.update {
                        it.copy(
                            usernameAvailability = if (available) {
                                UsernameAvailability.Available
                            } else {
                                UsernameAvailability.Taken
                            }
                        )
                    }
                },
                onFailure = { error ->
                    val offlineNow = !networkMonitor.isCurrentlyOnline()
                    _uiState.update {
                        it.copy(
                            isOnline = !offlineNow,
                            usernameAvailability = if (offlineNow) {
                                UsernameAvailability.Offline
                            } else {
                                UsernameAvailability.Error(
                                    error.message ?: "Não foi possível verificar o @username."
                                )
                            }
                        )
                    }
                }
            )
        }
    }

    private fun onWeeklyGoalTypeSelected(type: WeeklyGoalType) {
        val defaultTarget = when (type) {
            WeeklyGoalType.WORKOUTS_COUNT -> GameRules.DEFAULT_WEEKLY_WORKOUTS_TARGET
            WeeklyGoalType.POINTS -> GameRules.DEFAULT_WEEKLY_POINTS_TARGET
        }
        _uiState.update {
            it.copy(
                weeklyGoalType = type,
                weeklyGoalTarget = defaultTarget
            )
        }
    }

    private fun onWeeklyGoalTargetSelected(target: Int) {
        _uiState.update { it.copy(weeklyGoalTarget = target) }
    }

    private fun onNextStep() {
        val state = _uiState.value
        when (state.currentStep) {
            OnboardingStep.IDENTITY -> {
                if (!state.isOnline) {
                    emitMessage("Conecte-se à internet para reservar seu @username.")
                    return
                }
                if (!state.isDisplayNameValid) {
                    emitMessage("Informe seu nome com pelo menos ${GameRules.DISPLAY_NAME_MIN_LENGTH} caracteres.")
                    return
                }
                if (state.usernameAvailability != UsernameAvailability.Available) {
                    emitMessage("Escolha um @username válido e disponível para continuar.")
                    return
                }
                _uiState.update { it.copy(currentStep = OnboardingStep.WEEKLY_GOAL) }
            }

            OnboardingStep.WEEKLY_GOAL -> {
                _uiState.update { it.copy(currentStep = OnboardingStep.PERMISSIONS) }
            }

            OnboardingStep.PERMISSIONS -> {
                onAllowAndFinish()
            }
        }
    }

    private fun onPreviousStep() {
        if (_uiState.value.isSubmitting) return
        _uiState.update { state ->
            val previous = when (state.currentStep) {
                OnboardingStep.IDENTITY -> OnboardingStep.IDENTITY
                OnboardingStep.WEEKLY_GOAL -> OnboardingStep.IDENTITY
                OnboardingStep.PERMISSIONS -> OnboardingStep.WEEKLY_GOAL
            }
            state.copy(currentStep = previous)
        }
    }

    private fun onAllowAndFinish() {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _effects.send(OnboardingEffect.RequestRuntimePermissions)
        }
    }

    private fun submitOnboarding() {
        val state = _uiState.value
        if (state.isSubmitting) return

        if (!networkMonitor.isCurrentlyOnline()) {
            _uiState.update { it.copy(isOnline = false) }
            emitMessage("Sem conexão com a internet para salvar seu perfil na nuvem.")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }

            val result = authRepository.completeOnboarding(
                displayName = state.displayName,
                username = state.username,
                weeklyGoalType = state.weeklyGoalType,
                weeklyGoalTarget = state.weeklyGoalTarget
            )

            result.fold(
                onSuccess = {
                    _uiState.update { it.copy(isSubmitting = false) }
                    _effects.send(OnboardingEffect.NavigateToHome)
                },
                onFailure = { error ->
                    // Em condição de corrida, outro atleta pode ter reservado o mesmo @username entre
                    // o check inicial e o submit; retorna à etapa de identidade já sinalizando o conflito.
                    if (error is UsernameAlreadyTakenException) {
                        _uiState.update {
                            it.copy(
                                isSubmitting = false,
                                currentStep = OnboardingStep.IDENTITY,
                                usernameAvailability = UsernameAvailability.Taken
                            )
                        }
                    } else {
                        _uiState.update { it.copy(isSubmitting = false) }
                    }
                    _effects.send(
                        OnboardingEffect.ShowMessage(
                            error.message ?: "Não foi possível finalizar o cadastro. Tente novamente."
                        )
                    )
                }
            )
        }
    }

    private fun emitMessage(message: String) {
        viewModelScope.launch {
            _effects.send(OnboardingEffect.ShowMessage(message))
        }
    }

    private companion object {
        const val USERNAME_DEBOUNCE_MS = 450L
    }
}
