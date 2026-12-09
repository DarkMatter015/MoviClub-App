package com.moviclub.app.features.profile.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.repository.UserRepository
import com.moviclub.app.core.domain.GameRules
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel de edição do perfil público do atleta.
 * Permite alterar apenas o nome de exibição (`displayName`), mantendo `@username` e foto Google imutáveis.
 */
@HiltViewModel
class EditProfileViewModel @Inject constructor(
    private val userRepository: UserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditProfileUiState())
    val uiState: StateFlow<EditProfileUiState> = _uiState.asStateFlow()

    private val _effects = Channel<EditProfileEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    init {
        loadCurrentProfile()
    }

    fun onAction(action: EditProfileAction) {
        when (action) {
            is EditProfileAction.DisplayNameChanged -> onDisplayNameChanged(action.value)
            EditProfileAction.SaveClicked -> saveProfile()
        }
    }

    private fun loadCurrentProfile() {
        viewModelScope.launch {
            // Snapshot único (`firstOrNull`) evita sobrescrever o que o usuário já começou a digitar
            // caso o perfil receba alguma atualização em segundo plano.
            val profile = userRepository.observeCurrentUserProfile().firstOrNull()
            if (profile != null) {
                val cleanDisplayName = profile.displayName.trim()
                val normalizedUsername = profile.username.trim().lowercase()
                _uiState.update { state ->
                    state.copy(
                        displayName = cleanDisplayName,
                        initialDisplayName = cleanDisplayName,
                        username = normalizedUsername,
                        photoUrl = profile.photoUrl,
                        isLoading = false
                    )
                }
            } else {
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    private fun onDisplayNameChanged(rawValue: String) {
        val limited = rawValue.take(GameRules.DISPLAY_NAME_MAX_LENGTH)
        _uiState.update { it.copy(displayName = limited) }
    }

    private fun saveProfile() {
        val state = _uiState.value
        if (!state.canSave) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            val result = userRepository.updateDisplayName(state.displayName)
            _uiState.update { it.copy(isSaving = false) }

            result.fold(
                onSuccess = { updated ->
                    _uiState.update {
                        it.copy(
                            displayName = updated.displayName,
                            initialDisplayName = updated.displayName
                        )
                    }
                    _effects.send(EditProfileEffect.ProfileSaved)
                },
                onFailure = { error ->
                    _effects.send(
                        EditProfileEffect.ShowMessage(
                            error.message
                                ?: "Não foi possível salvar as alterações. Tente novamente."
                        )
                    )
                }
            )
        }
    }
}
