package com.moviclub.app.features.profile.edit

import androidx.compose.runtime.Immutable
import com.moviclub.app.core.domain.GameRules

@Immutable
data class EditProfileUiState(
    val displayName: String = "",
    val initialDisplayName: String = "",
    val username: String = "",
    val photoUrl: String? = null,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false
) {
    val isDisplayNameValid: Boolean
        get() = displayName.trim().length in
            GameRules.DISPLAY_NAME_MIN_LENGTH..GameRules.DISPLAY_NAME_MAX_LENGTH

    val hasChanges: Boolean
        get() = displayName.trim() != initialDisplayName

    val canSave: Boolean
        get() = !isLoading && !isSaving && hasChanges && isDisplayNameValid
}

sealed interface EditProfileAction {
    data class DisplayNameChanged(val value: String) : EditProfileAction
    data object SaveClicked : EditProfileAction
}

sealed interface EditProfileEffect {
    data object ProfileSaved : EditProfileEffect
    data class ShowMessage(val message: String) : EditProfileEffect
}
