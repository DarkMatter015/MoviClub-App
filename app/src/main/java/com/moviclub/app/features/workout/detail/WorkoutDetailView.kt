package com.moviclub.app.features.workout.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.designsystem.components.OsmRouteMapView
import com.moviclub.app.core.domain.model.CompletedGymExercise
import com.moviclub.app.core.domain.model.GymSetEntry
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.SyncStatus
import com.moviclub.app.core.domain.model.Workout
import com.moviclub.app.core.sync.sanitizeSyncErrorForUser
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.workout.components.CompletedGymExercisesSection
import com.moviclub.app.features.workout.components.WorkoutMetric
import com.moviclub.app.features.workout.components.computePaceSecPerKm
import com.moviclub.app.features.workout.components.countPerformedExercises
import com.moviclub.app.features.workout.components.formatAverageSpeedKmh
import com.moviclub.app.features.workout.components.formatCadence
import com.moviclub.app.features.workout.components.formatDistanceKm
import com.moviclub.app.features.workout.components.formatFullDateTime
import com.moviclub.app.features.workout.components.formatHumanDuration
import com.moviclub.app.features.workout.components.formatMultiplier
import com.moviclub.app.features.workout.components.formatPaceMinPerKm
import com.moviclub.app.features.workout.components.formatShortDateTime
import com.moviclub.app.features.workout.components.formatVolumeKg

/**
 * Tela de detalhe de um treino concluído.
 *
 * Exibe mapa OSM com marcadores de início/fim (modalidades outdoor), grade de métricas,
 * breakdown completo dos exercícios/séries de academia, descrição e card de status de sync.
 * Ações de editar/excluir e reenviar ficam disponíveis apenas enquanto `canEditOrDelete` for verdadeiro.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutDetailView(
    uiState: WorkoutDetailUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (WorkoutDetailAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val workout = uiState.workout

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Column {
                        Text(
                            text = workout?.modality?.displayName ?: "Detalhe do Treino",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (workout != null && workout.startedAt > 0L) {
                            Text(
                                text = formatFullDateTime(workout.startedAt),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                },
                actions = {
                    // Regra offline-only: oculta menu de edição/exclusão assim que o treino sincroniza na nuvem.
                    if (workout != null && workout.canEditOrDelete) {
                        Box {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(
                                    imageVector = Icons.Outlined.MoreVert,
                                    contentDescription = "Opções do treino"
                                )
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false },
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Editar descrição") },
                                    onClick = {
                                        menuExpanded = false
                                        onAction(WorkoutDetailAction.OpenEditDescriptionDialog)
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = "Excluir treino",
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onAction(WorkoutDetailAction.OpenDeleteDialog)
                                    }
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                }
            }

            workout == null -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Treino não encontrado.",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (workout.modality.usesLocation && uiState.routePoints.isNotEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            OsmRouteMapView(
                                routePoints = uiState.routePoints,
                                currentLocation = uiState.routePoints.lastOrNull(),
                                followCurrentLocation = false,
                                showStartAndEndMarkers = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp)
                                    .clip(RoundedCornerShape(20.dp))
                            )
                        }
                    }

                    DetailMetricsGrid(workout = workout)

                    if (workout.modality == Modality.GYM && workout.gymExercises.isNotEmpty()) {
                        CompletedGymExercisesSection(exercises = workout.gymExercises)
                    }

                    if (!workout.description.isNullOrBlank()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Descrição",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = workout.description,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    SyncStatusDetailCard(
                        workout = workout,
                        onRetrySync = { onAction(WorkoutDetailAction.RetrySync) }
                    )
                }
            }
        }
    }

    if (uiState.showEditDescriptionDialog) {
        AlertDialog(
            onDismissRequest = { onAction(WorkoutDetailAction.DismissEditDescriptionDialog) },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Editar descrição") },
            text = {
                OutlinedTextField(
                    value = uiState.editDescriptionDraft,
                    onValueChange = { onAction(WorkoutDetailAction.UpdateDescriptionDraft(it)) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Descrição do treino") },
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = { onAction(WorkoutDetailAction.ConfirmEditDescription) },
                    enabled = !uiState.isProcessing,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(onClick = { onAction(WorkoutDetailAction.DismissEditDescriptionDialog) }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (uiState.showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { onAction(WorkoutDetailAction.DismissDeleteDialog) },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Excluir treino?") },
            text = {
                Text(
                    "Este treino ainda não foi sincronizado e será removido permanentemente deste dispositivo."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { onAction(WorkoutDetailAction.ConfirmDeleteWorkout) },
                    enabled = !uiState.isProcessing
                ) {
                    Text(
                        text = "Excluir",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { onAction(WorkoutDetailAction.DismissDeleteDialog) }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun DetailMetricsGrid(workout: Workout) {
    val pointsValue = if (workout.weeklyBonusAwarded > 0) {
        "+${workout.points} (+${workout.weeklyBonusAwarded})"
    } else {
        "+${workout.points}"
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        WorkoutMetric(
            value = pointsValue,
            label = "PONTOS (${formatMultiplier(workout.modality)})",
            highlightAccent = true,
            modifier = Modifier.fillMaxWidth()
        )

        when (workout.modality) {
            Modality.WALKING -> {
                val pace = computePaceSecPerKm(workout.activeDurationSec, workout.distanceMeters)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkoutMetric(
                        value = formatHumanDuration(workout.activeDurationSec),
                        label = "DURAÇÃO ATIVA",
                        modifier = Modifier.weight(1f)
                    )
                    WorkoutMetric(
                        value = formatDistanceKm(workout.distanceMeters),
                        label = "DISTÂNCIA (KM)",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkoutMetric(
                        value = "${workout.steps}",
                        label = "PASSOS",
                        modifier = Modifier.weight(1f)
                    )
                    WorkoutMetric(
                        value = formatPaceMinPerKm(pace),
                        label = "RITMO MÉDIO (MIN/KM)",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkoutMetric(
                        value = formatCadence(workout.steps, workout.activeDurationSec),
                        label = "CADÊNCIA (PASSOS/MIN)",
                        modifier = Modifier.weight(1f)
                    )
                    WorkoutMetric(
                        value = "${workout.caloriesKcal}",
                        label = "CALORIAS (KCAL)",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Modality.RUNNING -> {
                val pace = computePaceSecPerKm(workout.activeDurationSec, workout.distanceMeters)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkoutMetric(
                        value = formatHumanDuration(workout.activeDurationSec),
                        label = "DURAÇÃO ATIVA",
                        modifier = Modifier.weight(1f)
                    )
                    WorkoutMetric(
                        value = formatDistanceKm(workout.distanceMeters),
                        label = "DISTÂNCIA (KM)",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkoutMetric(
                        value = formatPaceMinPerKm(pace),
                        label = "PACE MÉDIO (MIN/KM)",
                        modifier = Modifier.weight(1f)
                    )
                    WorkoutMetric(
                        value = formatAverageSpeedKmh(workout.activeDurationSec, workout.distanceMeters),
                        label = "VELOCIDADE MÉDIA (KM/H)",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkoutMetric(
                        value = "${workout.steps}",
                        label = "PASSOS",
                        modifier = Modifier.weight(1f)
                    )
                    WorkoutMetric(
                        value = "${workout.caloriesKcal}",
                        label = "CALORIAS (KCAL)",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Modality.GYM -> {
                val exercisesDone = countPerformedExercises(workout.gymExercises)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkoutMetric(
                        value = formatHumanDuration(workout.activeDurationSec),
                        label = "DURAÇÃO ATIVA",
                        modifier = Modifier.weight(1f)
                    )
                    WorkoutMetric(
                        value = formatVolumeKg(workout.totalVolumeKg),
                        label = "VOLUME TOTAL (KG)",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WorkoutMetric(
                        value = "${workout.completedSetsCount}",
                        label = "SÉRIES CONCLUÍDAS",
                        modifier = Modifier.weight(1f)
                    )
                    WorkoutMetric(
                        value = "$exercisesDone",
                        label = "EXERCÍCIOS FEITOS",
                        modifier = Modifier.weight(1f)
                    )
                }
                WorkoutMetric(
                    value = "${workout.caloriesKcal}",
                    label = "CALORIAS (KCAL)",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun SyncStatusDetailCard(
    workout: Workout,
    onRetrySync: () -> Unit
) {
    val (containerColor, contentColor, icon, title, subtitle) = when (workout.syncStatus) {
        SyncStatus.SYNCED -> DetailSyncStyle(
            containerColor = MoviClubTheme.colors.successContainer,
            contentColor = MoviClubTheme.colors.success,
            icon = Icons.Outlined.CloudDone,
            title = "Sincronizado",
            subtitle = workout.syncedAt?.let { "Confirmado em ${formatShortDateTime(it)}" }
                ?: "Confirmado na nuvem"
        )

        SyncStatus.PENDING, SyncStatus.SYNCING -> DetailSyncStyle(
            containerColor = MoviClubTheme.colors.warningContainer,
            contentColor = MoviClubTheme.colors.warning,
            icon = Icons.Outlined.CloudUpload,
            title = if (workout.syncStatus == SyncStatus.SYNCING) "Sincronizando..." else "Pendente na fila offline",
            subtitle = "Será enviado automaticamente ao conectar à internet"
        )

        SyncStatus.FAILED -> DetailSyncStyle(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.error,
            icon = Icons.Outlined.ErrorOutline,
            title = "Falha na sincronização",
            subtitle = sanitizeSyncErrorForUser(workout.lastSyncError)
                ?: "Toque para tentar enviar novamente"
        )
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = containerColor,
                    shape = CircleShape
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        modifier = Modifier.padding(8.dp).size(18.dp),
                        tint = contentColor
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = contentColor
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Botão manual de reenvio exibido apenas para treinos ainda não sincronizados (PENDING/FAILED/SYNCING).
            if (workout.canEditOrDelete) {
                OutlinedButton(
                    onClick = onRetrySync,
                    modifier = Modifier.fillMaxWidth(),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Tentar enviar agora", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private data class DetailSyncStyle(
    val containerColor: androidx.compose.ui.graphics.Color,
    val contentColor: androidx.compose.ui.graphics.Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val title: String,
    val subtitle: String
)

@Preview(showBackground = true)
@Composable
private fun WorkoutDetailGymPreview() {
    MoviClubTheme {
        WorkoutDetailView(
            uiState = WorkoutDetailUiState(
                isLoading = false,
                workout = Workout(
                    id = "w1",
                    modality = Modality.GYM,
                    durationSeconds = 3_120,
                    distanceMeters = 0.0,
                    averageIntensity = 2.4,
                    startedAt = 1_764_669_600_000,
                    description = "Treino de força focado em progressão de carga",
                    points = 210,
                    caloriesKcal = 280,
                    intensitySamples = listOf(1.4f, 2.2f, 3.5f, 2.8f, 3.1f, 1.9f),
                    syncStatus = SyncStatus.PENDING,
                    gymExercises = listOf(
                        CompletedGymExercise(
                            exerciseId = "bench",
                            name = "Supino Reto com Barra",
                            primaryMuscle = "peito",
                            sets = listOf(
                                GymSetEntry(1, 60.0, 10, true),
                                GymSetEntry(2, 62.5, 8, true)
                            )
                        )
                    )
                )
            ),
            snackbarHostState = SnackbarHostState(),
            onAction = {},
            onNavigateBack = {}
        )
    }
}
