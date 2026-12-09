package com.moviclub.app.features.training.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.SyncStatus
import com.moviclub.app.core.domain.model.Workout
import com.moviclub.app.core.theme.MoviClubTheme

/** Item de histórico exibindo título/modalidade, data, métricas principais, pontos e status de sync. */
@Composable
fun WorkoutHistoryItem(
    workout: Workout,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = workout.modality.icon,
                    contentDescription = workout.modality.displayName,
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    // Prioriza descrição personalizada; usa nome da modalidade como fallback para treinos sem título.
                    text = workout.description?.takeIf { it.isNotBlank() } ?: workout.modality.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatDateTime(workout.startedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = buildList {
                        add(formatDuration(workout.durationSeconds))
                        if (workout.modality.usesLocation && workout.distanceMeters > 0.0) {
                            add(formatDistance(workout.distanceMeters))
                        }
                    }.joinToString("  •  "),
                    style = MoviClubTheme.telemetry.small,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "+${workout.points} pts",
                    style = MoviClubTheme.telemetry.medium,
                    color = MaterialTheme.colorScheme.secondary
                )
                SyncStatusBadge(workout.syncStatus)
            }
        }
    }
}

@Composable
private fun SyncStatusBadge(status: SyncStatus) {
    val (label, color) = when (status) {
        SyncStatus.SYNCED -> "Sincronizado" to MoviClubTheme.colors.success
        SyncStatus.PENDING, SyncStatus.SYNCING -> "Aguardando rede" to MoviClubTheme.colors.warning
        SyncStatus.FAILED -> "Falha no envio" to MaterialTheme.colorScheme.error
    }
    Text(
        text = label,
        modifier = Modifier
            .background(color.copy(alpha = 0.12f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelSmall,
        color = color
    )
}

@Preview(showBackground = true)
@Composable
private fun WorkoutHistoryItemPreview() {
    MoviClubTheme {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WorkoutHistoryItem(
                workout = Workout(
                    id = "1",
                    modality = Modality.RUNNING,
                    durationSeconds = 2_460,
                    distanceMeters = 5_230.0,
                    averageIntensity = 3.1,
                    startedAt = 1_764_669_600_000,
                    description = "Corrida no parque",
                    points = 145,
                    syncStatus = SyncStatus.SYNCED
                ),
                onClick = {}
            )
            WorkoutHistoryItem(
                workout = Workout(
                    id = "2",
                    modality = Modality.GYM,
                    durationSeconds = 3_900,
                    distanceMeters = 0.0,
                    averageIntensity = 1.8,
                    startedAt = 1_764_583_200_000,
                    points = 98,
                    syncStatus = SyncStatus.PENDING
                ),
                onClick = {}
            )
        }
    }
}
