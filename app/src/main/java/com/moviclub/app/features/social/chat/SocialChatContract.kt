package com.moviclub.app.features.social.chat

import com.moviclub.app.core.domain.model.ChatMessage
import com.moviclub.app.core.domain.model.ChatReactionType

/** Estado da tela de chat 1-a-1, incluindo status de treino do amigo e seletor de reação ativo. */
data class SocialChatUiState(
    val isOnline: Boolean = true,
    val currentUid: String = "",
    val friendUid: String = "",
    val friendName: String = "",
    val friendUsername: String = "",
    val friendPhotoUrl: String? = null,
    val friendStreak: Int = 0,
    val friendTrainedToday: Boolean = false,
    val messages: List<ChatMessage> = emptyList(),
    val messageInput: String = "",
    val isSending: Boolean = false,
    val activeReactionTargetMessageId: String? = null
)

/** Ações disparadas pela UI do chat privado. */
sealed interface SocialChatAction {
    data class MessageInputChanged(val value: String) : SocialChatAction
    data object SendMessage : SocialChatAction
    data class OpenReactionPicker(val messageId: String) : SocialChatAction
    data object DismissReactionPicker : SocialChatAction
    data class ToggleReaction(val messageId: String, val reaction: ChatReactionType) : SocialChatAction
}

sealed interface SocialChatEffect {
    data class ShowMessage(val message: String) : SocialChatEffect
}
