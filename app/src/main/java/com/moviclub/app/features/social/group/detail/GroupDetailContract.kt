package com.moviclub.app.features.social.group.detail

import com.moviclub.app.core.domain.model.RankingEntry
import com.moviclub.app.core.domain.model.SocialGroup

/** Ciclo mensal exibido no ranking interno do grupo. */
enum class GroupCycleTab(val label: String) {
    CURRENT_MONTH("Mês Atual"),
    PREVIOUS_MONTH("Mês Anterior")
}

/**
 * Estado da tela de detalhes de grupo, incluindo ranking mensal e diálogos de edição/saída/exclusão.
 */
data class GroupDetailUiState(
    val isOnline: Boolean = true,
    val isLoading: Boolean = true,
    val currentUid: String = "",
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
) {
    val isOwner: Boolean
        get() = group != null && group.ownerUid == currentUid
}

sealed interface GroupDetailAction {
    data class SelectCycle(val cycle: GroupCycleTab) : GroupDetailAction
    data object Refresh : GroupDetailAction
    data object ShareInviteCode : GroupDetailAction
    data object OpenEditDialog : GroupDetailAction
    data object DismissEditDialog : GroupDetailAction
    data class EditNameChanged(val value: String) : GroupDetailAction
    data class EditDescriptionChanged(val value: String) : GroupDetailAction
    data object SubmitEditGroup : GroupDetailAction
    data object RequestLeaveGroup : GroupDetailAction
    data object DismissLeaveDialog : GroupDetailAction
    data object ConfirmLeaveGroup : GroupDetailAction
    data object RequestDeleteGroup : GroupDetailAction
    data object DismissDeleteDialog : GroupDetailAction
    data object ConfirmDeleteGroup : GroupDetailAction
}

sealed interface GroupDetailEffect {
    data class LaunchShareCode(val text: String) : GroupDetailEffect
    data object NavigateBack : GroupDetailEffect
    data class ShowMessage(val message: String) : GroupDetailEffect
}
