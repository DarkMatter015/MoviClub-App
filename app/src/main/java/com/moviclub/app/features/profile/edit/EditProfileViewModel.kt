package com.moviclub.app.features.profile.edit

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val UsernameRegex = Regex("^[a-z0-9_]{3,20}$")

@Immutable
data class EditProfileUiState(
    val displayName: String = "Atleta MoviClub",
    val username: String = "seu_usuario",
    val displayNameError: String? = null,
    val usernameError: String? = null
) {
    val canSave: Boolean
        get() = displayName.trim().length >= 2 &&
            UsernameRegex.matches(username) &&
            displayNameError == null &&
            usernameError == null
}

sealed interface EditProfileAction {
    data class DisplayNameChanged(val value: String) : EditProfileAction
    data class UsernameChanged(val value: String) : EditProfileAction
    data object Save : EditProfileAction
    data object Back : EditProfileAction
}

sealed interface EditProfileEffect {
    data class Saved(val displayName: String, val username: String) : EditProfileEffect
    data object NavigateBack : EditProfileEffect
}

class EditProfileViewModel(
    initialDisplayName: String = "Atleta MoviClub",
    initialUsername: String = "seu_usuario"
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        EditProfileUiState(
            displayName = initialDisplayName,
            username = initialUsername
        )
    )
    val uiState: StateFlow<EditProfileUiState> = _uiState.asStateFlow()

    private val effects = Channel<EditProfileEffect>(Channel.BUFFERED)
    val effect: Flow<EditProfileEffect> = effects.receiveAsFlow()

    fun onAction(action: EditProfileAction) {
        when (action) {
            is EditProfileAction.DisplayNameChanged -> {
                val trimmed = action.value.take(40)
                val error = if (trimmed.trim().length < 2) {
                    "Informe pelo menos 2 caracteres."
                } else {
                    null
                }
                _uiState.update { it.copy(displayName = trimmed, displayNameError = error) }
            }

            is EditProfileAction.UsernameChanged -> {
                val normalized = action.value.lowercase().trim().take(20)
                val error = when {
                    normalized.length < 3 -> "Mínimo de 3 caracteres."
                    !UsernameRegex.matches(normalized) -> "Use apenas letras minúsculas, números e _."
                    else -> null
                }
                _uiState.update { it.copy(username = normalized, usernameError = error) }
            }

            EditProfileAction.Save -> {
                val state = _uiState.value
                if (!state.canSave) return
                // TODO: validar unicidade em usernames/{username} no Firestore e salvar no Room.
                sendEffect(
                    EditProfileEffect.Saved(
                        displayName = state.displayName.trim(),
                        username = state.username
                    )
                )
            }

            EditProfileAction.Back -> sendEffect(EditProfileEffect.NavigateBack)
        }
    }

    private fun sendEffect(effect: EditProfileEffect) {
        viewModelScope.launch { effects.send(effect) }
    }
}
