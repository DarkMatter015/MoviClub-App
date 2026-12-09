package com.moviclub.app.features.social.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VpnKey
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.GroupVisibility
import com.moviclub.app.core.domain.model.SocialGroup
import com.moviclub.app.core.theme.MoviClubTheme

/**
 * Extensão de [LazyListScope] para a seção de Grupos dentro da aba Rankings:
 * atalhos (`Criar Grupo` / `Entrar c/ Código`), lista `Meus Grupos` e busca de grupos públicos.
 */
fun LazyListScope.groupsSectionItems(
    myGroups: List<SocialGroup>,
    publicGroups: List<SocialGroup>,
    publicGroupQuery: String,
    isOnline: Boolean,
    busyActionIds: Set<String>,
    onCreateGroupClick: () -> Unit,
    onJoinByCodeClick: () -> Unit,
    onPublicGroupQueryChanged: (String) -> Unit,
    onJoinPublicGroupClick: (String) -> Unit,
    onOpenGroupDetailClick: (String) -> Unit
) {
    item(key = "groups_quick_actions") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onCreateGroupClick,
                enabled = isOnline,
                shape = CircleShape,
                modifier = Modifier.weight(1f).height(48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                )
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(" Criar Grupo", maxLines = 1)
            }

            OutlinedButton(
                onClick = onJoinByCodeClick,
                enabled = isOnline,
                shape = CircleShape,
                modifier = Modifier.weight(1f).height(48.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Icon(Icons.Outlined.VpnKey, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(" Entrar c/ Código", maxLines = 1)
            }
        }
    }

    item(key = "my_groups_header") {
        Text(
            text = "Meus Grupos",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 4.dp)
        )
    }

    if (myGroups.isEmpty()) {
        item(key = "my_groups_empty") {
            SocialCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Você ainda não participa de nenhum grupo.",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = "Crie um grupo privado com seus amigos ou participe de um grupo público abaixo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        items(
            items = myGroups,
            key = { "my_group_${it.id}" }
        ) { group ->
            MyGroupCard(
                group = group,
                onClick = { onOpenGroupDetailClick(group.id) }
            )
        }
    }

    item(key = "explore_groups_header") {
        Column(
            modifier = Modifier.padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Explorar Grupos Públicos",
                style = MaterialTheme.typography.titleMedium
            )
            OutlinedTextField(
                value = publicGroupQuery,
                onValueChange = onPublicGroupQueryChanged,
                enabled = isOnline,
                singleLine = true,
                placeholder = { Text("Buscar grupo público por nome...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (publicGroups.isEmpty()) {
        item(key = "public_groups_empty") {
            SocialCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (isOnline) {
                        "Nenhum grupo público encontrado."
                    } else {
                        "Conecte-se à internet para explorar grupos públicos."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    } else {
        items(
            items = publicGroups,
            key = { "pub_group_${it.id}" }
        ) { group ->
            PublicGroupCard(
                group = group,
                isOnline = isOnline,
                isBusy = group.id in busyActionIds,
                onJoinClick = { onJoinPublicGroupClick(group.id) }
            )
        }
    }
}

@Composable
private fun MyGroupCard(
    group: SocialGroup,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = group.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    GroupVisibilityBadge(visibility = group.visibility)
                }
                Text(
                    text = "${group.membersCount} membro(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    text = group.currentUserRank?.let { "#$it" } ?: "Ver",
                    style = MoviClubTheme.telemetry.medium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun PublicGroupCard(
    group: SocialGroup,
    isOnline: Boolean,
    isBusy: Boolean,
    onJoinClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = group.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (group.description.isNotBlank()) {
                    Text(
                        text = group.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${group.membersCount} membro(s) • Inicia com 0 pts",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = onJoinClick,
                enabled = isOnline && !isBusy,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(if (isBusy) "..." else "Participar")
            }
        }
    }
}

@Composable
fun GroupVisibilityBadge(
    visibility: GroupVisibility,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (visibility == GroupVisibility.PUBLIC) {
                    Icons.Outlined.Public
                } else {
                    Icons.Outlined.Lock
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = if (visibility == GroupVisibility.PUBLIC) "Público" else "Privado",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
