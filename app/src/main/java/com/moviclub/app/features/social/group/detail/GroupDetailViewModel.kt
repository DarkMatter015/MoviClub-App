package com.moviclub.app.features.social.group.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.data.repository.SocialRepository
import com.moviclub.app.core.domain.model.RankingEntry
import com.moviclub.app.core.domain.model.SocialGroup
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.util.DateTimeKeys
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.YearMonth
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
 * ViewModel da tela de detalhes de grupo.
 *
 * Carrega metadados e ranking do grupo para o mês atual ou anterior (`GroupCycleTab`),
 * expõe compartilhamento do código de convite e gerencia ações de dono (editar/encerrar)
 * ou de membro (sair do grupo).
 */
@HiltViewModel
class GroupDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val socialRepository: SocialRepository,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val groupId: String = checkNotNull(savedStateHandle["groupId"])

    private data class InternalState(
        val isLoading: Boolean = true,
        val group: SocialGroup? = null,
        val selectedCycle: GroupCycleTab = GroupCycleTab.CURRENT_MONTH,
        val entries: List<RankingEntry> = emptyList(),
        val currentUserEntry: RankingEntry? = null,
        val showEditDialog: Boolean = false,
        val editNameInput: String = "",
        val editDescriptionInput: String = "",
        val showLeaveConfirmDialog: Boolean = false,
        val showDeleteConfirmDialog: Boolean = false,
        val isMutating: Boolean = false
    )

    private val internalState = MutableStateFlow(InternalState())
    private val _effects = Channel<GroupDetailEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    val uiState: StateFlow<GroupDetailUiState> = combine(
        networkMonitor.isOnline,
        authRepository.observeCurrentUserProfile(),
        internalState
    ) { isOnline, profile, state ->
        GroupDetailUiState(
            isOnline = isOnline,
            isLoading = state.isLoading,
            currentUid = profile?.uid ?: authRepository.currentUserUid.orEmpty(),
            group = state.group,
            selectedCycle = state.selectedCycle,
            entries = state.entries,
            currentUserEntry = state.currentUserEntry,
            showEditDialog = state.showEditDialog,
            editNameInput = state.editNameInput,
            editDescriptionInput = state.editDescriptionInput,
            showLeaveConfirmDialog = state.showLeaveConfirmDialog,
            showDeleteConfirmDialog = state.showDeleteConfirmDialog,
            isMutating = state.isMutating
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GroupDetailUiState()
    )

    init {
        loadDetail()
    }

    fun onAction(action: GroupDetailAction) {
        when (action) {
            is GroupDetailAction.SelectCycle -> {
                internalState.update { it.copy(selectedCycle = action.cycle) }
                loadDetail(action.cycle)
            }
            GroupDetailAction.Refresh -> loadDetail()
            GroupDetailAction.ShareInviteCode -> shareInviteCode()
            GroupDetailAction.OpenEditDialog -> {
                val g = internalState.value.group ?: return
                internalState.update {
                    it.copy(
                        showEditDialog = true,
                        editNameInput = g.name,
                        editDescriptionInput = g.description
                    )
                }
            }
            GroupDetailAction.DismissEditDialog -> internalState.update { it.copy(showEditDialog = false) }
            is GroupDetailAction.EditNameChanged -> internalState.update { it.copy(editNameInput = action.value.take(40)) }
            is GroupDetailAction.EditDescriptionChanged -> internalState.update { it.copy(editDescriptionInput = action.value.take(140)) }
            GroupDetailAction.SubmitEditGroup -> submitEditGroup()
            GroupDetailAction.RequestLeaveGroup -> internalState.update { it.copy(showLeaveConfirmDialog = true) }
            GroupDetailAction.DismissLeaveDialog -> internalState.update { it.copy(showLeaveConfirmDialog = false) }
            GroupDetailAction.ConfirmLeaveGroup -> confirmLeaveGroup()
            GroupDetailAction.RequestDeleteGroup -> internalState.update { it.copy(showDeleteConfirmDialog = true) }
            GroupDetailAction.DismissDeleteDialog -> internalState.update { it.copy(showDeleteConfirmDialog = false) }
            GroupDetailAction.ConfirmDeleteGroup -> confirmDeleteGroup()
        }
    }

    /** Busca metadados do grupo e ranking do ciclo [cycle] (`YYYY-MM`). */
    private fun loadDetail(cycle: GroupCycleTab = internalState.value.selectedCycle) {
        if (!networkMonitor.isCurrentlyOnline()) {
            internalState.update { it.copy(isLoading = false) }
            sendMessage("Conecte-se à internet para carregar os detalhes do grupo.")
            return
        }

        val monthKey = when (cycle) {
            GroupCycleTab.CURRENT_MONTH -> DateTimeKeys.currentMonthKey()
            GroupCycleTab.PREVIOUS_MONTH -> YearMonth.now().minusMonths(1).toString()
        }

        viewModelScope.launch {
            internalState.update { it.copy(isLoading = true) }
            val result = socialRepository.getGroupDetail(groupId, monthKey)
            internalState.update { it.copy(isLoading = false) }
            result.onSuccess { detail ->
                internalState.update {
                    it.copy(
                        group = detail.group,
                        entries = detail.entries,
                        currentUserEntry = detail.currentUserEntry
                    )
                }
            }.onFailure { error ->
                sendMessage(error.message ?: "Erro ao carregar o grupo.")
            }
        }
    }

    private fun shareInviteCode() {
        val g = internalState.value.group ?: return
        val text = "Entre no meu grupo \"${g.name}\" no MoviClub usando o código: ${g.inviteCode}"
        viewModelScope.launch { _effects.send(GroupDetailEffect.LaunchShareCode(text)) }
    }

    /** Persiste novo nome/descrição do grupo (apenas dono) e recarrega os detalhes atualizados. */
    private fun submitEditGroup() {
        if (!networkMonitor.isCurrentlyOnline()) {
            sendMessage("Conecte-se à internet para editar o grupo.")
            return
        }
        val state = internalState.value
        viewModelScope.launch {
            internalState.update { it.copy(isMutating = true) }
            val res = socialRepository.updateGroup(
                groupId = groupId,
                name = state.editNameInput,
                description = state.editDescriptionInput
            )
            internalState.update { it.copy(isMutating = false) }
            res.onSuccess {
                internalState.update { it.copy(showEditDialog = false) }
                loadDetail()
            }.onFailure { sendMessage(it.message ?: "Erro ao editar grupo.") }
        }
    }

    /** Remove o usuário atual do grupo e navega de volta em caso de sucesso. */
    private fun confirmLeaveGroup() {
        viewModelScope.launch {
            internalState.update { it.copy(isMutating = true) }
            val res = socialRepository.leaveGroup(groupId)
            internalState.update { it.copy(isMutating = false, showLeaveConfirmDialog = false) }
            res.onSuccess {
                _effects.send(GroupDetailEffect.NavigateBack)
            }.onFailure { sendMessage(it.message ?: "Erro ao sair do grupo.") }
        }
    }

    /** Encerra o grupo permanentemente (exclusivo do dono) e fecha a tela ao concluir. */
    private fun confirmDeleteGroup() {
        viewModelScope.launch {
            internalState.update { it.copy(isMutating = true) }
            val res = socialRepository.deleteGroup(groupId)
            internalState.update { it.copy(isMutating = false, showDeleteConfirmDialog = false) }
            res.onSuccess {
                _effects.send(GroupDetailEffect.NavigateBack)
            }.onFailure { sendMessage(it.message ?: "Erro ao encerrar grupo.") }
        }
    }

    private fun sendMessage(message: String) {
        viewModelScope.launch { _effects.send(GroupDetailEffect.ShowMessage(message)) }
    }
}
