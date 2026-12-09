package com.moviclub.app.features.social.chat

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.local.dao.SocialCacheDao
import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.data.repository.ChatRepository
import com.moviclub.app.core.domain.model.ChatReactionType
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.sync.SocialNotificationMonitor
import com.moviclub.app.core.util.DateTimeKeys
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
 * ViewModel do chat 1-a-1 com um amigo.
 *
 * Registra o `friendUid` ativo em [SocialNotificationMonitor] enquanto a tela está aberta
 * para suprimir notificações redundantes da conversa atual, e combina mensagens do cache Room
 * com dados atualizados do amigo (streak efetivo e treino no dia).
 */
@HiltViewModel
class SocialChatViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val chatRepository: ChatRepository,
    socialCacheDao: SocialCacheDao,
    private val networkMonitor: NetworkMonitor,
    private val socialNotificationMonitor: SocialNotificationMonitor
) : ViewModel() {

    private val friendUid: String = checkNotNull(savedStateHandle["friendUid"])
    private val initialName: String = savedStateHandle.get<String>("friendName").orEmpty()
    private val initialUsername: String = savedStateHandle.get<String>("friendUsername").orEmpty()

    init {
        // Suprime notificações locais deste chat enquanto o usuário estiver com a conversa aberta.
        socialNotificationMonitor.setActiveChatFriendUid(friendUid)
    }

    override fun onCleared() {
        socialNotificationMonitor.clearActiveChatFriendUid(friendUid)
        super.onCleared()
    }

    private data class InputState(
        val messageInput: String = "",
        val isSending: Boolean = false,
        val activeReactionTargetMessageId: String? = null
    )

    private val inputState = MutableStateFlow(InputState())
    private val _effects = Channel<SocialChatEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    val uiState: StateFlow<SocialChatUiState> = combine(
        networkMonitor.isOnline,
        authRepository.observeCurrentUserProfile(),
        socialCacheDao.observeFriends(),
        chatRepository.observeMessages(friendUid),
        inputState
    ) { isOnline, profile, friends, messages, input ->
        val cachedFriend = friends.firstOrNull { it.friendUid == friendUid }
        val todayKey = DateTimeKeys.todayLocalDateKey()
        val effectiveStreak = cachedFriend?.let {
            DateTimeKeys.effectiveStreak(it.currentStreak, it.lastWorkoutDate)
        } ?: 0

        SocialChatUiState(
            isOnline = isOnline,
            currentUid = profile?.uid ?: authRepository.currentUserUid.orEmpty(),
            friendUid = friendUid,
            friendName = cachedFriend?.displayName ?: initialName.ifBlank { "Atleta MoviClub" },
            friendUsername = cachedFriend?.username ?: initialUsername,
            friendPhotoUrl = cachedFriend?.photoUrl,
            friendStreak = effectiveStreak,
            friendTrainedToday = cachedFriend?.lastWorkoutDate == todayKey,
            messages = messages,
            messageInput = input.messageInput,
            isSending = input.isSending,
            activeReactionTargetMessageId = input.activeReactionTargetMessageId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SocialChatUiState(
            friendUid = friendUid,
            friendName = initialName.ifBlank { "Atleta MoviClub" },
            friendUsername = initialUsername
        )
    )

    fun onAction(action: SocialChatAction) {
        when (action) {
            is SocialChatAction.MessageInputChanged -> {
                inputState.update { it.copy(messageInput = action.value.take(1000)) }
            }
            SocialChatAction.SendMessage -> sendMessage()
            is SocialChatAction.OpenReactionPicker -> {
                inputState.update { it.copy(activeReactionTargetMessageId = action.messageId) }
            }
            SocialChatAction.DismissReactionPicker -> {
                inputState.update { it.copy(activeReactionTargetMessageId = null) }
            }
            is SocialChatAction.ToggleReaction -> toggleReaction(action.messageId, action.reaction)
        }
    }

    /**
     * Limpa o campo otimisticamente ao enviar e restaura o texto caso a chamada remota falhe,
     * evitando perda da mensagem digitada.
     */
    private fun sendMessage() {
        val text = inputState.value.messageInput.trim()
        if (text.isEmpty() || inputState.value.isSending) return
        if (!networkMonitor.isCurrentlyOnline()) {
            sendMessageEffect("Conecte-se à internet para enviar mensagens.")
            return
        }

        viewModelScope.launch {
            inputState.update { it.copy(isSending = true, messageInput = "") }
            val result = chatRepository.sendMessage(friendUid, text)
            inputState.update { it.copy(isSending = false) }
            result.onFailure { error ->
                inputState.update { it.copy(messageInput = text) }
                sendMessageEffect(error.message ?: "Não foi possível enviar a mensagem.")
            }
        }
    }

    /** Fecha o popup de reações e alterna a reação escolhida para a mensagem no Firestore/Room. */
    private fun toggleReaction(messageId: String, reaction: ChatReactionType) {
        inputState.update { it.copy(activeReactionTargetMessageId = null) }
        if (!networkMonitor.isCurrentlyOnline()) {
            sendMessageEffect("Conecte-se à internet para reagir às mensagens.")
            return
        }
        viewModelScope.launch {
            chatRepository.toggleMessageReaction(friendUid, messageId, reaction)
                .onFailure { error ->
                    sendMessageEffect(error.message ?: "Erro ao registrar reação.")
                }
        }
    }

    private fun sendMessageEffect(message: String) {
        viewModelScope.launch { _effects.send(SocialChatEffect.ShowMessage(message)) }
    }
}
