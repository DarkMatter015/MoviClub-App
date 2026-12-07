package com.moviclub.app.features.social.group.create

import com.moviclub.app.core.domain.model.GroupVisibility

data class CreateGroupUiState(
    val isOnline: Boolean = true,
    val name: String = "",
    val description: String = "",
    val visibility: GroupVisibility = GroupVisibility.PRIVATE,
    val isSubmitting: Boolean = false
)

sealed interface CreateGroupAction {
    data class NameChanged(val value: String) : CreateGroupAction
    data class DescriptionChanged(val value: String) : CreateGroupAction
    data class VisibilityChanged(val visibility: GroupVisibility) : CreateGroupAction
    data object Submit : CreateGroupAction
}

sealed interface CreateGroupEffect {
    data class GroupCreated(val groupId: String) : CreateGroupEffect
    data class ShowMessage(val message: String) : CreateGroupEffect
}
