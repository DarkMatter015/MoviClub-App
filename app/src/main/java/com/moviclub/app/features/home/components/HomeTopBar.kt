package com.moviclub.app.features.home.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.home.HomeSyncDisplayStatus

/**
 * Cabeçalho da Home com saudação ao atleta, chip de ofensiva diária e botão de status de nuvem.
 */
@Composable
fun HomeTopBar(
    firstName: String,
    streakDays: Int,
    trainedToday: Boolean,
    syncStatus: HomeSyncDisplayStatus,
    pendingSyncCount: Int,
    failedSyncCount: Int,
    onSyncClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "MOVICLUB",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary
            )
            Text(
                text = "Olá, $firstName",
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StreakChip(
                streakDays = streakDays,
                trainedToday = trainedToday
            )
            SyncStatusButton(
                syncStatus = syncStatus,
                pendingSyncCount = pendingSyncCount,
                failedSyncCount = failedSyncCount,
                onClick = onSyncClick
            )
        }
    }
}

@Composable
private fun StreakChip(
    streakDays: Int,
    trainedToday: Boolean,
    modifier: Modifier = Modifier
) {
    val containerColor = if (trainedToday) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.surface
    }
    val contentColor = if (trainedToday) {
        MaterialTheme.colorScheme.onSecondary
    } else {
        MaterialTheme.colorScheme.secondary
    }
    val border = if (trainedToday) {
        null
    } else {
        BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary)
    }

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = containerColor,
        border = border
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.LocalFireDepartment,
                contentDescription = if (trainedToday) "Ofensiva ativa hoje" else "Dia aberto para manter ofensiva",
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (streakDays == 1) "1 dia" else "$streakDays dias",
                style = MoviClubTheme.telemetry.small,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
        }
    }
}

/**
 * Ícone clicável de status da sincronização com badge numérico para treinos pendentes/falhos.
 */
@Composable
private fun SyncStatusButton(
    syncStatus: HomeSyncDisplayStatus,
    pendingSyncCount: Int,
    failedSyncCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val icon = when (syncStatus) {
        HomeSyncDisplayStatus.SYNCED -> Icons.Outlined.CloudDone
        HomeSyncDisplayStatus.SYNCING -> Icons.Outlined.CloudSync
        HomeSyncDisplayStatus.OFFLINE -> Icons.Outlined.CloudOff
        HomeSyncDisplayStatus.PENDING -> Icons.Outlined.CloudUpload
        HomeSyncDisplayStatus.ERROR -> Icons.Outlined.SyncProblem
    }
    val tint = when (syncStatus) {
        HomeSyncDisplayStatus.SYNCED -> MoviClubTheme.colors.success
        HomeSyncDisplayStatus.SYNCING -> MaterialTheme.colorScheme.secondary
        HomeSyncDisplayStatus.OFFLINE -> if (pendingSyncCount > 0) {
            MoviClubTheme.colors.warning
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
        HomeSyncDisplayStatus.PENDING -> MoviClubTheme.colors.warning
        HomeSyncDisplayStatus.ERROR -> MaterialTheme.colorScheme.error
    }
    val badgeCount = when (syncStatus) {
        HomeSyncDisplayStatus.SYNCED -> 0
        HomeSyncDisplayStatus.SYNCING -> pendingSyncCount
        HomeSyncDisplayStatus.OFFLINE -> pendingSyncCount
        HomeSyncDisplayStatus.PENDING -> pendingSyncCount
        HomeSyncDisplayStatus.ERROR -> failedSyncCount.coerceAtLeast(pendingSyncCount)
    }
    val badgeContainerColor = when (syncStatus) {
        HomeSyncDisplayStatus.ERROR -> MaterialTheme.colorScheme.error
        HomeSyncDisplayStatus.SYNCING -> MaterialTheme.colorScheme.secondary
        else -> MoviClubTheme.colors.warning
    }
    val badgeContentColor = when (syncStatus) {
        HomeSyncDisplayStatus.ERROR -> MaterialTheme.colorScheme.onError
        HomeSyncDisplayStatus.SYNCING -> MaterialTheme.colorScheme.onSecondary
        else -> MaterialTheme.colorScheme.onPrimary
    }
    val contentDescription = when (syncStatus) {
        HomeSyncDisplayStatus.SYNCED -> "Tudo sincronizado"
        HomeSyncDisplayStatus.SYNCING -> "Sincronizando treinos"
        HomeSyncDisplayStatus.OFFLINE -> if (pendingSyncCount > 0) {
            "Offline com $pendingSyncCount treino(s) pendente(s)"
        } else {
            "Sem conexão com a internet"
        }
        HomeSyncDisplayStatus.PENDING -> "$pendingSyncCount pendente(s) de sincronização"
        HomeSyncDisplayStatus.ERROR -> "Falha ao sincronizar treinos"
    }

    IconButton(onClick = onClick, modifier = modifier) {
        if (badgeCount > 0) {
            BadgedBox(
                badge = {
                    Badge(
                        containerColor = badgeContainerColor,
                        contentColor = badgeContentColor
                    ) {
                        Text(badgeCount.toString())
                    }
                }
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = tint
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeTopBarOpenDayPreview() {
    MoviClubTheme {
        HomeTopBar(
            firstName = "Allan",
            streakDays = 5,
            trainedToday = false,
            syncStatus = HomeSyncDisplayStatus.SYNCED,
            pendingSyncCount = 0,
            failedSyncCount = 0,
            onSyncClick = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeTopBarTrainedPendingPreview() {
    MoviClubTheme {
        HomeTopBar(
            firstName = "Allan",
            streakDays = 6,
            trainedToday = true,
            syncStatus = HomeSyncDisplayStatus.PENDING,
            pendingSyncCount = 2,
            failedSyncCount = 0,
            onSyncClick = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}