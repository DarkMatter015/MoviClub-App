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
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.LocalFireDepartment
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

@Composable
fun HomeTopBar(
    firstName: String,
    streakDays: Int,
    trainedToday: Boolean,
    pendingSyncCount: Int,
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
                pendingSyncCount = pendingSyncCount,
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

@Composable
private fun SyncStatusButton(
    pendingSyncCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasPending = pendingSyncCount > 0
    IconButton(onClick = onClick, modifier = modifier) {
        if (hasPending) {
            BadgedBox(
                badge = {
                    Badge(
                        containerColor = MoviClubTheme.colors.warning,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Text(pendingSyncCount.toString())
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.Outlined.CloudUpload,
                    contentDescription = "$pendingSyncCount pendente(s) de sincronização",
                    tint = MoviClubTheme.colors.warning
                )
            }
        } else {
            Icon(
                imageVector = Icons.Outlined.CloudDone,
                contentDescription = "Tudo sincronizado",
                tint = MoviClubTheme.colors.success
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
            pendingSyncCount = 0,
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
            pendingSyncCount = 2,
            onSyncClick = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}