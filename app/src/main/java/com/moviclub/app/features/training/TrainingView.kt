package com.moviclub.app.features.training

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.calculator.LevelCalculator
import com.moviclub.app.core.domain.model.GymRoutine
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.RoutineExerciseTemplate
import com.moviclub.app.core.domain.model.SyncStatus
import com.moviclub.app.core.domain.model.Workout
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.training.components.EmptyHistoryCard
import com.moviclub.app.features.training.components.GymRoutineCard
import com.moviclub.app.features.training.components.ModalityLevelCard
import com.moviclub.app.features.training.components.TrainingStatsSection
import com.moviclub.app.features.training.components.WorkoutHistoryItem

private const val CONTENT_TYPE_HISTORY = "history"
private const val CONTENT_TYPE_ROUTINE = "gym_routine"

/**
 * Tela principal da aba Treinos.
 *
 * Organiza em um único `LazyColumn` os cards horizontais de modalidade/nível, a lista contextual
 * de fichas de academia (exibida apenas quando [Modality.GYM] está selecionada), o resumo de
 * métricas por período e o histórico filtrável de treinos.
 */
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

        // Seção de fichas personalizadas é exibida contextualmente apenas na modalidade Academia.
        if (uiState.selectedModality == Modality.GYM) {
            item(key = "gym_routines_header") {
                GymRoutinesHeader(
                    onCreateRoutine = { onAction(TrainingAction.CreateGymRoutine) },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
            }

            if (uiState.gymRoutines.isEmpty()) {
                item(key = "gym_routines_empty") {
                    EmptyGymRoutinesCard(
                        onCreateRoutine = { onAction(TrainingAction.CreateGymRoutine) }
                    )
                }
            } else {
                items(
                    items = uiState.gymRoutines,
                    key = { "routine_${it.id}" },
                    contentType = { CONTENT_TYPE_ROUTINE }
                ) { routine ->
                    GymRoutineCard(
                        routine = routine,
                        onStartRoutine = { onAction(TrainingAction.StartGymRoutine(routine.id)) },
                        onEditRoutine = { onAction(TrainingAction.EditGymRoutine(routine.id)) },
                        onDeleteRoutine = { onAction(TrainingAction.RequestDeleteGymRoutine(routine)) }
                    )
                }
            }
        }

        item(key = "stats") {
            Column(
                modifier = Modifier.padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionTitle("Resumo")
                TrainingStatsSection(
                    period = uiState.statsPeriod,
                    stats = uiState.stats,
                    onSelectPeriod = { onAction(TrainingAction.SelectStatsPeriod(it)) }
                )
            }
        }

        item(key = "history_header") {
            Column(
                modifier = Modifier.padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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

    // Confirmação modal antes de remover a ficha; treinos já concluídos não são afetados.
    val pendingDelete = uiState.routineToDelete
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { onAction(TrainingAction.DismissDeleteGymRoutine) },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Excluir ficha?") },
            text = {
                Text(
                    "A ficha \"${pendingDelete.name}\" será removida. Seus treinos já realizados permanecem no histórico."
                )
            },
            confirmButton = {
                TextButton(onClick = { onAction(TrainingAction.ConfirmDeleteGymRoutine) }) {
                    Text(
                        text = "Excluir",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { onAction(TrainingAction.DismissDeleteGymRoutine) }) {
                    Text("Cancelar")
                }
            }
        )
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
                Text(
                    text = "INICIAR TREINO LIVRE",
                    fontWeight = FontWeight.Bold
                )
            }
            OutlinedIconButton(
                onClick = { onAction(TrainingAction.OpenSensorDiagnostics) },
                modifier = Modifier.size(54.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Icon(Icons.Outlined.Sensors, contentDescription = "Diagnóstico de sensores")
            }
        }
    }
}

@Composable
private fun GymRoutinesHeader(
    onCreateRoutine: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SectionTitle(
            text = "Minhas Fichas de Academia",
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        OutlinedButton(
            onClick = onCreateRoutine,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
        ) {
            Icon(
                imageVector = Icons.Outlined.Add,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "Nova Ficha",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun EmptyGymRoutinesCard(
    onCreateRoutine: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.FitnessCenter,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Monte suas fichas de treino",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = "Salve seus treinos A, B ou C com exercícios, séries, repetições e cargas para registrar tudo em segundos na academia.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onCreateRoutine,
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Criar primeira ficha", fontWeight = FontWeight.SemiBold)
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
                selectedModality = Modality.GYM,
                gymRoutines = listOf(
                    GymRoutine(
                        id = "r1",
                        uid = "u1",
                        name = "Treino A — Superiores",
                        exercises = listOf(
                            RoutineExerciseTemplate("1", "Supino Reto", "peito", plannedSets = 4),
                            RoutineExerciseTemplate("2", "Remada Curvada", "costas", plannedSets = 4)
                        )
                    )
                ),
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
