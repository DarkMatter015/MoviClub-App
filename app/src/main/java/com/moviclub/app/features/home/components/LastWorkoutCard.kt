package com.moviclub.app.features.home.components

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudUpload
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

@Composable
fun LastWorkoutCard(
    workout: Workout?,
    onClickWorkout: (workoutId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (workout == null) {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Nenhum treino registrado ainda", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Seu treino mais recente aparecerá aqui assim que você finalizar sua primeira sessão.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    val isSynced = workout.syncStatus == SyncStatus.SYNCED
    val syncColor = when (workout.syncStatus) {
        SyncStatus.SYNCED -> MoviClubTheme.colors.success
        SyncStatus.PENDING, SyncStatus.SYNCING -> MoviClubTheme.colors.warning
        SyncStatus.FAILED -> MaterialTheme.colorScheme.error
    }

    Card(
        onClick = { onClickWorkout(workout.id) },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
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
                    imageVector = workout.modality.homeIcon,
                    contentDescription = workout.modality.displayName,
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = workout.description?.takeIf { it.isNotBlank() } ?: workout.modality.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatWorkoutDate(workout.startedAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "+${workout.points} pts",
                    style = MoviClubTheme.telemetry.medium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Icon(
                    imageVector = if (isSynced) Icons.Outlined.CloudDone else Icons.Outlined.CloudUpload,
                    contentDescription = if (isSynced) "Sincronizado" else "Pendente de sincronização",
                    tint = syncColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LastWorkoutCardPreview() {
    MoviClubTheme {
        LastWorkoutCard(
            workout = Workout(
                id = "w1",
                modality = Modality.RUNNING,
                durationSeconds = 2_400,
                distanceMeters = 5_100.0,
                averageIntensity = 3.0,
                startedAt = 1_764_669_600_000,
                description = "Corrida no parque",
                points = 145,
                syncStatus = SyncStatus.SYNCED
            ),
            onClickWorkout = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}