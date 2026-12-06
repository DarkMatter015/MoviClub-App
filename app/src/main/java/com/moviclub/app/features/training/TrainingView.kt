package com.moviclub.app.features.training

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.calculator.LevelCalculator
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.SyncStatus
import com.moviclub.app.core.domain.model.Workout
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.training.components.EmptyHistoryCard
import com.moviclub.app.features.training.components.ModalityLevelCard
import com.moviclub.app.features.training.components.TrainingStatsSection
import com.moviclub.app.features.training.components.WorkoutHistoryItem

private const val CONTENT_TYPE_HISTORY = "history"

@Composable
fun TrainingView(
    uiState: TrainingUiState,
    onAction: (TrainingAction) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") { TrainingHeader() }

        item(key = "modalities") {
            ModalitiesSection(
                uiState = uiState,
                onAction = onAction,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item(key = "stats") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle("Resumo")
                TrainingStatsSection(
                    period = uiState.statsPeriod,
                    stats = uiState.stats,
                    onSelectPeriod = { onAction(TrainingAction.SelectStatsPeriod(it)) }
                )
            }
        }

        item(key = "history_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle("Histórico")
                HistoryFilterChips(
                    selected = uiState.historyFilter,
                    onSelect = { onAction(TrainingAction.SelectHistoryFilter(it)) }
                )
            }
        }

        if (uiState.history.isEmpty()) {
            item(key = "history_empty") {
                EmptyHistoryCard(
                    selectedModality = uiState.selectedModality,
                    hasNoWorkouts = uiState.hasNoWorkouts
                )
            }
        } else {
            items(
                items = uiState.history,
                key = { it.id },
                contentType = { CONTENT_TYPE_HISTORY }
            ) { workout ->
                WorkoutHistoryItem(
                    workout = workout,
                    onClick = { onAction(TrainingAction.OpenWorkout(workout.id)) }
                )
            }
        }
    }
}

@Composable
private fun TrainingHeader(modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("MOVIMENTO", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        Text("Treinos", style = MaterialTheme.typography.headlineMedium)
        Text("Escolha seu ritmo para hoje.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier = modifier, style = MaterialTheme.typography.titleLarge)
}

@Composable
private fun ModalitiesSection(
    uiState: TrainingUiState,
    onAction: (TrainingAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionTitle("Modalidades e níveis")
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            uiState.modalities.forEach { progress ->
                ModalityLevelCard(
                    progress = progress,
                    isSelected = progress.modality == uiState.selectedModality,
                    onClick = { onAction(TrainingAction.SelectModality(progress.modality)) },
                    modifier = Modifier.width(210.dp)
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { onAction(TrainingAction.StartWorkout) },
                modifier = Modifier.weight(1f).height(54.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                )
            ) {
                Text("INICIAR ${uiState.selectedModality.displayName.uppercase()}", fontWeight = FontWeight.Bold)
            }
            OutlinedIconButton(
                onClick = { onAction(TrainingAction.OpenSensorDiagnostics) },
                modifier = Modifier.size(54.dp)
            ) {
                Icon(Icons.Outlined.Sensors, contentDescription = "Diagnóstico de sensores")
            }
        }
    }
}

@Composable
private fun HistoryFilterChips(
    selected: HistoryFilter,
    onSelect: (HistoryFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HistoryFilter.entries.forEach { filter ->
            FilterChip(
                selected = filter == selected,
                onClick = { onSelect(filter) },
                label = { Text(filter.label) },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    }
}

private val PreviewWorkouts = listOf(
    Workout("w1", Modality.RUNNING, 2_460, 5_230.0, 3.1, 1_764_669_600_000, "Corrida no parque", 145, SyncStatus.SYNCED),
    Workout("w2", Modality.GYM, 3_900, 0.0, 1.8, 1_764_583_200_000, null, 98, SyncStatus.PENDING),
    Workout("w3", Modality.WALKING, 1_800, 2_100.0, 1.2, 1_764_496_800_000, null, 62, SyncStatus.SYNCED),
    Workout("w4", Modality.RUNNING, 3_000, 7_800.0, 3.4, 1_764_410_400_000, "Longão", 410, SyncStatus.SYNCED)
)

@Preview(showBackground = true, heightDp = 1200)
@Composable
private fun TrainingViewPreview() {
    MoviClubTheme {
        TrainingView(
            uiState = TrainingUiState(
                modalities = Modality.entries.map { LevelCalculator.progressFor(it, PreviewWorkouts) },
                selectedModality = Modality.RUNNING,
                stats = TrainingStats(
                    workouts = PreviewWorkouts.size,
                    points = PreviewWorkouts.sumOf { it.points },
                    activeMinutes = PreviewWorkouts.sumOf { it.durationSeconds } / 60
                ),
                history = PreviewWorkouts,
                hasNoWorkouts = false
            ),
            onAction = {}
        )
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun TrainingViewEmptyPreview() {
    MoviClubTheme {
        TrainingView(
            uiState = TrainingUiState(
                modalities = Modality.entries.map { LevelCalculator.progressFor(it, emptyList()) }
            ),
            onAction = {}
        )
    }
}
