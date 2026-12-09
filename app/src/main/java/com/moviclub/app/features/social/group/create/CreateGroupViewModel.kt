package com.moviclub.app.features.social.group.create

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.repository.SocialRepository
import com.moviclub.app.core.domain.model.GroupVisibility
import com.moviclub.app.core.sync.NetworkMonitor
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel responsável pela validação de tamanho dos campos e criação de grupo
 * (público ou privado) via [SocialRepository.createGroup].
 */
@HiltViewModel
class CreateGroupViewModel @Inject constructor(
    private val socialRepository: SocialRepository,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private data class FormState(
        val name: String = "",
        val description: String = "",
        val visibility: GroupVisibility = GroupVisibility.PRIVATE,
        val isSubmitting: Boolean = false
    )

    private val formState = MutableStateFlow(FormState())
    private val _effects = Channel<CreateGroupEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    val uiState: StateFlow<CreateGroupUiState> = combine(
        networkMonitor.isOnline,
        formState
    ) { isOnline, form ->
        CreateGroupUiState(
            isOnline = isOnline,
            name = form.name,
            description = form.description,
            visibility = form.visibility,
            isSubmitting = form.isSubmitting
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CreateGroupUiState()
    )

    fun onAction(action: CreateGroupAction) {
        when (action) {
            is CreateGroupAction.NameChanged -> formState.update { it.copy(name = action.value.take(40)) }
            is CreateGroupAction.DescriptionChanged -> formState.update { it.copy(description = action.value.take(140)) }
            is CreateGroupAction.VisibilityChanged -> formState.update { it.copy(visibility = action.visibility) }
            CreateGroupAction.Submit -> submit()
        }
    }

    /** Valida conectividade, evita submissões duplicadas e emite [CreateGroupEffect.GroupCreated]. */
    private fun submit() {
        val current = formState.value
        if (current.isSubmitting) return
        if (!networkMonitor.isCurrentlyOnline()) {
            sendMessage("Conecte-se à internet para criar um grupo.")
            return
        }
        viewModelScope.launch {
            formState.update { it.copy(isSubmitting = true) }
            val result = socialRepository.createGroup(
                name = current.name,
                description = current.description,
                visibility = current.visibility
            )
            formState.update { it.copy(isSubmitting = false) }
            result.onSuccess { group ->
                _effects.send(CreateGroupEffect.GroupCreated(group.id))
            }.onFailure { error ->
                sendMessage(error.message ?: "Não foi possível criar o grupo.")
            }
        }
    }

    private fun sendMessage(message: String) {
        viewModelScope.launch { _effects.send(CreateGroupEffect.ShowMessage(message)) }
    }
}
