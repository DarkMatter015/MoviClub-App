package com.moviclub.app.features.social.group.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.GroupVisibility
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.RankingEntry
import com.moviclub.app.core.domain.model.SocialGroup
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.social.components.GroupVisibilityBadge
import com.moviclub.app.features.social.components.RankingListRow
import com.moviclub.app.features.social.components.SocialCard
import com.moviclub.app.features.social.components.SocialOfflineBanner

/**
 * Tela de detalhes do grupo exibindo visibilidade, código de convite, filtro de ciclo mensal,
 * ranking dos membros e menu contextual distinto para dono (`Editar`/`Encerrar`) e membro (`Sair`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupDetailView(
    uiState: GroupDetailUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (GroupDetailAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = { Text(uiState.group?.name ?: "Grupo", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    if (uiState.group != null) {
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(Icons.Outlined.MoreVert, contentDescription = "Opções")
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                if (uiState.isOwner) {
                                    DropdownMenuItem(
                                        text = { Text("Editar grupo") },
                                        enabled = uiState.isOnline,
                                        onClick = {
                                            menuExpanded = false
                                            onAction(GroupDetailAction.OpenEditDialog)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Encerrar grupo", color = MaterialTheme.colorScheme.error) },
                                        enabled = uiState.isOnline,
                                        onClick = {
                                            menuExpanded = false
                                            onAction(GroupDetailAction.RequestDeleteGroup)
                                        }
                                    )
                                } else {
                                    DropdownMenuItem(
                                        text = { Text("Sair do grupo", color = MaterialTheme.colorScheme.error) },
                                        enabled = uiState.isOnline,
                                        onClick = {
                                            menuExpanded = false
                                            onAction(GroupDetailAction.RequestLeaveGroup)
                                        }
                                    )
                                }
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isLoading,
            onRefresh = { onAction(GroupDetailAction.Refresh) },
            modifier = Modifier.fillMaxSize().padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!uiState.isOnline) {
                    item(key = "group_offline") { SocialOfflineBanner() }
                }

                uiState.group?.let { group ->
                    item(key = "group_header") {
                        SocialCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GroupVisibilityBadge(visibility = group.visibility)
                                Text(
                                    text = "${group.membersCount} membro(s)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (group.description.isNotBlank()) {
                                Text(
                                    text = group.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = "CÓDIGO: ${group.inviteCode}",
                                        style = MoviClubTheme.telemetry.medium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onAction(GroupDetailAction.ShareInviteCode) },
                                    shape = CircleShape,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(" Convidar")
                                }
                            }
                        }
                    }
                }

                item(key = "group_cycle_tabs") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GroupCycleTab.entries.forEach { cycle ->
                            FilterChip(
                                selected = uiState.selectedCycle == cycle,
                                onClick = { onAction(GroupDetailAction.SelectCycle(cycle)) },
                                label = { Text(cycle.label) },
                                shape = CircleShape,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }

                if (uiState.isLoading) {
                    item(key = "group_loading") { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
                }

                if (uiState.entries.isEmpty() && !uiState.isLoading) {
                    item(key = "group_empty_entries") {
                        SocialCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Nenhuma pontuação registrada neste ciclo.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(
                        items = uiState.entries,
                        key = { "group_rank_${it.uid}" }
                    ) { entry ->
                        RankingListRow(
                            entry = entry,
                            isCurrentUser = entry.uid == uiState.currentUid
                        )
                    }
                }
            }
        }
    }

    if (uiState.showEditDialog) {
        AlertDialog(
            onDismissRequest = { onAction(GroupDetailAction.DismissEditDialog) },
            title = { Text("Editar grupo") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = uiState.editNameInput,
                        onValueChange = { onAction(GroupDetailAction.EditNameChanged(it)) },
                        label = { Text("Nome") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = uiState.editDescriptionInput,
                        onValueChange = { onAction(GroupDetailAction.EditDescriptionChanged(it)) },
                        label = { Text("Descrição") },
                        maxLines = 3
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { onAction(GroupDetailAction.SubmitEditGroup) },
                    enabled = !uiState.isMutating
                ) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { onAction(GroupDetailAction.DismissEditDialog) }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (uiState.showLeaveConfirmDialog) {
        AlertDialog(
            onDismissRequest = { onAction(GroupDetailAction.DismissLeaveDialog) },
            title = { Text("Sair do grupo?") },
            text = { Text("Você perderá acesso ao ranking deste grupo até entrar novamente.") },
            confirmButton = {
                Button(
                    onClick = { onAction(GroupDetailAction.ConfirmLeaveGroup) },
                    enabled = !uiState.isMutating,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Sair")
                }
            },
            dismissButton = {
                TextButton(onClick = { onAction(GroupDetailAction.DismissLeaveDialog) }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (uiState.showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { onAction(GroupDetailAction.DismissDeleteDialog) },
            title = { Text("Encerrar grupo?") },
            text = { Text("Essa ação remove o grupo e o código de convite permanentemente.") },
            confirmButton = {
                Button(
                    onClick = { onAction(GroupDetailAction.ConfirmDeleteGroup) },
                    enabled = !uiState.isMutating,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Encerrar")
                }
            },
            dismissButton = {
                TextButton(onClick = { onAction(GroupDetailAction.DismissDeleteDialog) }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun GroupDetailViewPreview() {
    MoviClubTheme {
        GroupDetailView(
            uiState = GroupDetailUiState(
                isLoading = false,
                currentUid = "u1",
                group = SocialGroup(
                    id = "g1",
                    name = "Corrida Matinal",
                    description = "Quem corre às 6h!",
                    visibility = GroupVisibility.PRIVATE,
                    inviteCode = "MOVI42",
                    ownerUid = "u1",
                    membersCount = 4,
                    isMember = true,
                    currentUserRank = 1
                ),
                entries = listOf(
                    RankingEntry("u1", 1, "Valber", "valber", null, 450, 3, League.BRONZE)
                )
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onAction = {},
            onNavigateBack = {}
        )
    }
}
