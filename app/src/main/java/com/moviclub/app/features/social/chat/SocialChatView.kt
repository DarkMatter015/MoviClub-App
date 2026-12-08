package com.moviclub.app.features.social.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.designsystem.components.UserAvatar
import com.moviclub.app.core.domain.model.ChatMessage
import com.moviclub.app.core.domain.model.ChatReactionType
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.social.components.SocialOfflineBanner
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SocialChatView(
    uiState: SocialChatUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (SocialChatAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)

    LaunchedEffect(uiState.messages.size) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    LaunchedEffect(imeBottom) {
        if (imeBottom > 0 && uiState.messages.isNotEmpty()) {
            listState.scrollToItem(uiState.messages.lastIndex)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Voltar")
                    }
                },
                title = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            displayName = uiState.friendName,
                            photoUrl = uiState.friendPhotoUrl,
                            size = 38.dp
                        )
                        Column {
                            Text(
                                text = uiState.friendName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val subtitle = buildString {
                                if (uiState.friendUsername.isNotBlank()) {
                                    append("@${uiState.friendUsername}")
                                }
                                if (uiState.friendStreak > 0) {
                                    if (isNotEmpty()) append(" • ")
                                    append("🔥 ${uiState.friendStreak}d")
                                }
                                if (uiState.friendTrainedToday) {
                                    if (isNotEmpty()) append(" • ")
                                    append("Treinou hoje")
                                }
                            }
                            if (subtitle.isNotBlank()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (uiState.friendTrainedToday) {
                                        MoviClubTheme.colors.success
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )

            if (!uiState.isOnline) {
                SocialOfflineBanner(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (uiState.messages.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                text = "Comece a conversa! Segure uma mensagem para reagir com emojis.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            items = uiState.messages,
                            key = { _, msg -> msg.id }
                        ) { index, message ->
                            val previousDate = uiState.messages.getOrNull(index - 1)?.let {
                                localDateFromMillis(it.createdAtMillis)
                            }
                            val currentDate = localDateFromMillis(message.createdAtMillis)
                            if (previousDate != currentDate) {
                                DayHeaderPill(date = currentDate)
                            }

                            ChatBubbleRow(
                                message = message,
                                isMine = message.senderUid == uiState.currentUid,
                                showReactionPicker = uiState.activeReactionTargetMessageId == message.id,
                                onLongPress = {
                                    if (uiState.isOnline) {
                                        onAction(SocialChatAction.OpenReactionPicker(message.id))
                                    }
                                },
                                onDismissPicker = { onAction(SocialChatAction.DismissReactionPicker) },
                                onSelectReaction = { reaction ->
                                    onAction(SocialChatAction.ToggleReaction(message.id, reaction))
                                }
                            )
                        }
                    }
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = uiState.messageInput,
                        onValueChange = { onAction(SocialChatAction.MessageInputChanged(it)) },
                        enabled = uiState.isOnline,
                        placeholder = {
                            Text(
                                if (uiState.isOnline) {
                                    "Mensagem..."
                                } else {
                                    "Conecte-se para enviar mensagens"
                                }
                            )
                        },
                        maxLines = 4,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.weight(1f)
                    )

                    IconButton(
                        onClick = { onAction(SocialChatAction.SendMessage) },
                        enabled = uiState.isOnline && uiState.messageInput.isNotBlank() && !uiState.isSending,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Enviar")
                    }
                }
            }
        }
    }
}

@Composable
private fun DayHeaderPill(date: LocalDate) {
    val today = LocalDate.now()
    val label = when (date) {
        today -> "Hoje"
        today.minusDays(1) -> "Ontem"
        else -> date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    }
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatBubbleRow(
    message: ChatMessage,
    isMine: Boolean,
    showReactionPicker: Boolean,
    onLongPress: () -> Unit,
    onDismissPicker: () -> Unit,
    onSelectReaction: (ChatReactionType) -> Unit
) {
    val bubbleShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (isMine) 18.dp else 4.dp,
        bottomEnd = if (isMine) 4.dp else 18.dp
    )
    val containerColor = if (isMine) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surface
    }
    val textColor = if (isMine) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val timeColor = if (isMine) {
        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        Box {
            Column(
                horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 290.dp)
                        .clip(bubbleShape)
                        .combinedClickable(
                            onClick = {},
                            onLongClick = onLongPress
                        ),
                    shape = bubbleShape,
                    color = containerColor,
                    border = if (isMine) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = textColor
                        )
                        Text(
                            text = formatMessageTime(message.createdAtMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = timeColor,
                            modifier = Modifier.align(Alignment.End)
                        )
                    }
                }

                if (message.reactionCounts.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        message.reactionCounts.entries.forEach { (type, count) ->
                            val isSelected = message.currentUserReaction == type
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    }
                                )
                            ) {
                                Text(
                                    text = if (count > 1) "${type.emoji} $count" else type.emoji,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }

            DropdownMenu(
                expanded = showReactionPicker,
                onDismissRequest = onDismissPicker,
                modifier = Modifier.background(MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ChatReactionType.entries.forEach { reaction ->
                        val active = message.currentUserReaction == reaction
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .combinedClickable(onClick = { onSelectReaction(reaction) }),
                            shape = CircleShape,
                            color = if (active) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ) {
                            Text(
                                text = reaction.emoji,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun localDateFromMillis(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

private fun formatMessageTime(millis: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))

@Preview(showBackground = true)
@Composable
private fun SocialChatViewPreview() {
    MoviClubTheme {
        SocialChatView(
            uiState = SocialChatUiState(
                currentUid = "u1",
                friendUid = "u2",
                friendName = "Ana Silva",
                friendUsername = "ana_run",
                friendStreak = 7,
                friendTrainedToday = true,
                messages = listOf(
                    ChatMessage(
                        id = "m1",
                        chatId = "u1_u2",
                        senderUid = "u2",
                        text = "Bora correr hoje no fim da tarde?",
                        reactionCounts = mapOf(ChatReactionType.FIRE to 1),
                        currentUserReaction = ChatReactionType.FIRE,
                        createdAtMillis = System.currentTimeMillis() - 300_000L
                    ),
                    ChatMessage(
                        id = "m2",
                        chatId = "u1_u2",
                        senderUid = "u1",
                        text = "Bora! 18h no parque!",
                        reactionCounts = emptyMap(),
                        currentUserReaction = null,
                        createdAtMillis = System.currentTimeMillis() - 60_000L
                    )
                )
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onAction = {},
            onNavigateBack = {}
        )
    }
}
