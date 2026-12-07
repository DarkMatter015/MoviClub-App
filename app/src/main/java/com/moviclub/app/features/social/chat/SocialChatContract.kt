package com.moviclub.app.features.social.chat

import com.moviclub.app.core.domain.model.ChatMessage
import com.moviclub.app.core.domain.model.ChatReactionType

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
