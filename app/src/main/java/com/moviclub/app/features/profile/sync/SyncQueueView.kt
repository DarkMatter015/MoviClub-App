package com.moviclub.app.features.profile.sync

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.SyncStatus
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.profile.components.ProfileSubScreenScaffold

@Composable
fun SyncQueueView(
    uiState: SyncQueueUiState,
    onAction: (SyncQueueAction) -> Unit,
    modifier: Modifier = Modifier
) {
    ProfileSubScreenScaffold(
        title = "Sincronização Offline",
        onNavigateBack = { onAction(SyncQueueAction.Back) },
        modifier = modifier
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "connectivity_banner") {
                ConnectivityBanner(isOnline = uiState.isOnline)
            }

            if (uiState.pendingItems.isEmpty()) {
                item(key = "empty_queue") {
                    EmptySyncQueueCard()
                }
            } else {
                item(key = "pending_title") {
                    Text(
                        text = "Treinos na fila (${uiState.pendingItems.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                items(
                    items = uiState.pendingItems,
                    key = { it.id }
                ) { item ->
                    PendingSyncCard(item = item)
                }
            }

            item(key = "sync_action") {
                Button(
                    onClick = { onAction(SyncQueueAction.SyncNow) },
                    enabled = uiState.isOnline && !uiState.isSyncing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (uiState.isSyncing) "  Sincronizando..." else "  Sincronizar Agora",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            item(key = "footer") {
                Text(
                    text = "Última sincronização: ${uiState.lastSyncLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ConnectivityBanner(isOnline: Boolean, modifier: Modifier = Modifier) {
    val accent = if (isOnline) MoviClubTheme.colors.success else MoviClubTheme.colors.warning
    val title = if (isOnline) "Online — Conectado ao Firebase" else "Offline — Salvando apenas localmente"
    val subtitle = if (isOnline) {
        "Treinos pendentes são enviados automaticamente em segundo plano."
    } else {
        "Seus treinos ficam seguros no dispositivo até a conexão voltar."
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.08f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isOnline) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = accent
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accent
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptySyncQueueCard(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "TUDO EM DIA",
                style = MaterialTheme.typography.labelMedium,
                color = MoviClubTheme.colors.success,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Nenhum treino pendente na fila",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Quando você treinar sem internet, as sessões aparecerão aqui e serão enviadas " +
                    "automaticamente com proteção contra duplicação.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PendingSyncCard(item: PendingSyncItem, modifier: Modifier = Modifier) {
    val badgeColor = if (item.status == SyncStatus.FAILED) {
        MaterialTheme.colorScheme.error
    } else {
        MoviClubTheme.colors.warning
    }
    val statusLabel = if (item.status == SyncStatus.FAILED) "Falha" else "Pendente"

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(item.modality.displayName, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${item.dateLabel} • Tentativas: ${item.attempts}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                item.errorMessage?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "+${item.points} pts",
                    style = MoviClubTheme.telemetry.medium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = statusLabel,
                    modifier = Modifier
                        .background(badgeColor.copy(alpha = 0.12f), CircleShape)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeColor
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SyncQueueEmptyPreview() {
    MoviClubTheme {
        SyncQueueView(
            uiState = SyncQueueUiState(
                isOnline = true,
                lastSyncLabel = "Hoje às 08:15"
            ),
            onAction = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun SyncQueuePendingPreview() {
    MoviClubTheme {
        SyncQueueView(
            uiState = SyncQueueUiState(
                isOnline = false,
                pendingItems = listOf(
                    PendingSyncItem("1", Modality.RUNNING, "06 dez • 18:20", 145, 1, SyncStatus.PENDING),
                    PendingSyncItem("2", Modality.GYM, "05 dez • 07:45", 98, 2, SyncStatus.FAILED, "Sem rede")
                ),
                lastSyncLabel = "04 dez às 19:30"
            ),
            onAction = {}
        )
    }
}
