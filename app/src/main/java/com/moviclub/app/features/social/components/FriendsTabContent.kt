package com.moviclub.app.features.social.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.designsystem.components.UserAvatar
import com.moviclub.app.core.domain.model.FriendRequestItem
import com.moviclub.app.core.domain.model.FriendSummary
import com.moviclub.app.core.domain.model.RelationshipState
import com.moviclub.app.core.domain.model.UserSearchResult
import com.moviclub.app.core.theme.MoviClubTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Conteúdo da aba Amigos com busca por `@username`, compartilhamento de convite,
 * solicitações pendentes (aceitar/recusar) e lista de amigos com preview do chat e indicador de treino diário.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FriendsTabContent(
    friends: List<FriendSummary>,
    incomingRequests: List<FriendRequestItem>,
    searchQuery: String,
    searchResults: List<UserSearchResult>,
    isSearchingUsers: Boolean,
    isRefreshing: Boolean,
    isOnline: Boolean,
    busyActionIds: Set<String>,
    onRefresh: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onSendFriendRequest: (String) -> Unit,
    onRespondRequest: (requestId: String, accept: Boolean) -> Unit,
    onRemoveFriend: (String) -> Unit,
    onOpenChat: (FriendSummary) -> Unit,
    onShareInvite: () -> Unit,
    modifier: Modifier = Modifier
) {
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "friends_search_invite") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChanged,
                        enabled = isOnline,
                        singleLine = true,
                        placeholder = { Text("Buscar por @username...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedButton(
                        onClick = onShareInvite,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("  Convidar para o MoviClub")
                    }

                    if (isSearchingUsers) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            // Só exibe resultados de busca após atingir o mínimo de 2 caracteres aceito pelo repositório.
            if (searchQuery.trim().removePrefix("@").length >= 2) {
                item(key = "search_results_header") {
                    Text(
                        text = "Resultados da busca",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                if (searchResults.isEmpty() && !isSearchingUsers) {
                    item(key = "search_results_empty") {
                        SocialCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Nenhum usuário encontrado com \"$searchQuery\".",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(
                        items = searchResults,
                        key = { "search_${it.uid}" }
                    ) { user ->
                        UserSearchResultRow(
                            user = user,
                            isOnline = isOnline,
                            isBusy = user.uid in busyActionIds,
                            onAddClick = { onSendFriendRequest(user.uid) }
                        )
                    }
                }
            }

            if (incomingRequests.isNotEmpty()) {
                item(key = "pending_requests_header") {
                    Text(
                        text = "Solicitações Pendentes (${incomingRequests.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                items(
                    items = incomingRequests,
                    key = { "req_${it.id}" }
                ) { request ->
                    FriendRequestCard(
                        request = request,
                        isOnline = isOnline,
                        isBusy = request.id in busyActionIds,
                        onAccept = { onRespondRequest(request.id, true) },
                        onDecline = { onRespondRequest(request.id, false) }
                    )
                }
            }

            item(key = "friends_list_header") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Amigos & Conversas",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${friends.size}",
                        style = MoviClubTheme.telemetry.small,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (friends.isEmpty()) {
                item(key = "friends_empty") {
                    SocialCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "MOVIMENTO COMPARTILHADO",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Encontre sua turma",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Busque amigos pelo @username para acompanhar streaks, treinos de hoje e conversar no chat privado.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(
                    items = friends,
                    key = { "friend_${it.uid}" }
                ) { friend ->
                    FriendChatRow(
                        friend = friend,
                        isOnline = isOnline,
                        isBusy = friend.uid in busyActionIds,
                        onOpenChat = { onOpenChat(friend) },
                        onRemoveFriend = { onRemoveFriend(friend.uid) }
                    )
                }
            }
        }
    }
}

@Composable
private fun UserSearchResultRow(
    user: UserSearchResult,
    isOnline: Boolean,
    isBusy: Boolean,
    onAddClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    displayName = user.displayName,
                    photoUrl = user.photoUrl,
                    size = 42.dp
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = user.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "@${user.username} • Nota ${user.profileScore}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when (user.relationshipState) {
                RelationshipState.NONE -> {
                    Button(
                        onClick = onAddClick,
                        enabled = isOnline && !isBusy,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        )
                    ) {
                        Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(" Adicionar")
                    }
                }
                RelationshipState.OUTGOING_PENDING -> StatusPill("Enviado")
                RelationshipState.INCOMING_PENDING -> StatusPill("Pendente")
                RelationshipState.ALREADY_FRIEND -> StatusPill("Amigo")
            }
        }
    }
}

@Composable
private fun StatusPill(label: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun FriendRequestCard(
    request: FriendRequestItem,
    isOnline: Boolean,
    isBusy: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    displayName = request.fromDisplayName,
                    photoUrl = request.fromPhotoUrl,
                    size = 42.dp
                )
                Column {
                    Text(
                        text = request.fromDisplayName,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "@${request.fromUsername}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAccept,
                    enabled = isOnline && !isBusy,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Aceitar")
                }
                OutlinedButton(
                    onClick = onDecline,
                    enabled = isOnline && !isBusy,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Recusar")
                }
            }
        }
    }
}

/** Linha de amigo com badge de treino hoje, streak, preview da última mensagem e menu de remoção. */
@Composable
private fun FriendChatRow(
    friend: FriendSummary,
    isOnline: Boolean,
    isBusy: Boolean,
    onOpenChat: () -> Unit,
    onRemoveFriend: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpenChat),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    UserAvatar(
                        displayName = friend.displayName,
                        photoUrl = friend.photoUrl,
                        size = 48.dp
                    )
                    if (friend.trainedToday) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(13.dp)
                                .clip(CircleShape)
                                .background(MoviClubTheme.colors.success)
                                .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = friend.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "🔥 ${friend.effectiveStreak}d",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    val subtitle = if (!friend.lastMessagePreview.isNullOrBlank()) {
                        friend.lastMessagePreview
                    } else {
                        "@${friend.username} • Nota ${friend.profileScore}"
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.End) {
                    friend.lastMessageAtMillis?.let { ts ->
                        Text(
                            text = formatShortTime(ts),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Chat,
                        contentDescription = "Abrir chat",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(top = 2.dp).size(18.dp)
                    )
                }

                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "Opções do amigo"
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Remover amigo",
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Medium
                                )
                            },
                            enabled = isOnline && !isBusy,
                            onClick = {
                                menuExpanded = false
                                onRemoveFriend()
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun formatShortTime(millis: Long): String {
    val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
    return formatter.format(Date(millis))
}
