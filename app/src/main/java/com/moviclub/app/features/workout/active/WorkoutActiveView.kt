package com.moviclub.app.features.workout.active

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.GpsNotFixed
import androidx.compose.material.icons.outlined.GpsOff
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moviclub.app.core.designsystem.components.OsmRouteMapView
import com.moviclub.app.core.domain.model.CompletedGymExercise
import com.moviclub.app.core.domain.model.GymSetEntry
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.hardware.sensor.GpsSignalStatus
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.workout.active.components.HevyGymExerciseCard
import com.moviclub.app.features.workout.components.WorkoutMetric
import com.moviclub.app.features.workout.components.formatCadence
import com.moviclub.app.features.workout.components.formatChronometer
import com.moviclub.app.features.workout.components.formatDistanceKm
import com.moviclub.app.features.workout.components.formatMultiplier
import com.moviclub.app.features.workout.components.formatPaceMinPerKm
import com.moviclub.app.features.workout.components.formatVolumeKg
import com.moviclub.app.features.workout.routine.ExerciseCatalogPickerSheet
import java.util.Locale

private val PtBr: Locale = Locale.forLanguageTag("pt-BR")

/**
 * Tela de treino ativo.
 *
 * Alterna o conteúdo principal conforme a modalidade:
 * - Outdoor (`WALKING` / `RUNNING`): cronômetro em destaque, métricas de distância/passos/pace e mapa OSM com polilinha ao vivo.
 * - Academia (`GYM`): grade compacta de volume/séries/pontos e lista expansível estilo Hevy para registro de séries, cargas e repetições.
 * Mantém a barra inferior flutuante com gradiente transparente sobre o conteúdo rolável.
 */
@Composable
fun WorkoutActiveView(
    uiState: WorkoutActiveUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (WorkoutActiveAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            ActiveWorkoutHeader(
                modality = uiState.modality,
                routineName = uiState.routineName,
                gpsStatus = uiState.gpsStatus,
                onMinimize = { onAction(WorkoutActiveAction.Minimize) }
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (uiState.modality) {
                Modality.WALKING, Modality.RUNNING -> {
                    OutdoorWorkoutContent(
                        uiState = uiState,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Modality.GYM -> {
                    GymWorkoutContent(
                        uiState = uiState,
                        onAction = onAction,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Barra inferior fixa com gradiente transparente sobreposta ao conteúdo rolável (padding inferior compensa a altura).
            ActiveWorkoutBottomBar(
                isPaused = uiState.isPaused,
                isFinishing = uiState.isFinishing,
                onTogglePause = { onAction(WorkoutActiveAction.TogglePause) },
                onFinish = { onAction(WorkoutActiveAction.RequestFinish) },
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    // Guarda anti-fraude/qualidade: alerta antes de finalizar sessões abaixo da duração mínima configurada.
    if (uiState.showShortWorkoutDialog) {
        val minMinutes = (uiState.minWorkoutSeconds / 60L).coerceAtLeast(1L)
        AlertDialog(
            onDismissRequest = { onAction(WorkoutActiveAction.DismissShortWorkoutDialog) },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Treino abaixo do tempo mínimo") },
            text = {
                Text(
                    "Treinos com menos de $minMinutes min não pontuam nem contam para a ofensiva. Deseja continuar gravando ou descartar esta sessão?"
                )
            },
            confirmButton = {
                Button(
                    onClick = { onAction(WorkoutActiveAction.DismissShortWorkoutDialog) },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Text("Continuar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { onAction(WorkoutActiveAction.ConfirmDiscardWorkout) }
                ) {
                    Text(
                        text = "Descartar",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        )
    }

    if (uiState.isPickerOpen) {
        ExerciseCatalogPickerSheet(
            exercises = uiState.catalogExercises,
            searchQuery = uiState.searchQuery,
            selectedMuscleFilter = uiState.selectedMuscleFilter,
            selectedEquipmentFilter = uiState.selectedEquipmentFilter,
            muscleFilters = uiState.muscleFilters,
            equipmentFilters = uiState.equipmentFilters,
            isLoading = uiState.isCatalogLoading,
            alreadyAddedIds = uiState.gymExercises.map { it.exerciseId }.toSet(),
            onSearchQueryChange = { onAction(WorkoutActiveAction.UpdateSearchQuery(it)) },
            onSelectMuscleFilter = { onAction(WorkoutActiveAction.SelectMuscleFilter(it)) },
            onSelectEquipmentFilter = { onAction(WorkoutActiveAction.SelectEquipmentFilter(it)) },
            onSelectExercise = { onAction(WorkoutActiveAction.AddGymExercise(it)) },
            onDismiss = { onAction(WorkoutActiveAction.DismissExercisePicker) }
        )
    }
}

@Composable
private fun ActiveWorkoutHeader(
    modality: Modality,
    routineName: String?,
    gpsStatus: GpsSignalStatus,
    onMinimize: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onMinimize) {
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = "Minimizar treino",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = CircleShape
            ) {
                Text(
                    text = "${modality.displayName.uppercase()} • ${formatMultiplier(modality)}",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }

            if (modality.usesLocation) {
                GpsStatusChip(status = gpsStatus)
            } else {
                Spacer(Modifier.width(48.dp))
            }
        }

        if (!routineName.isNullOrBlank() && modality == Modality.GYM) {
            Text(
                text = routineName,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GpsStatusChip(status: GpsSignalStatus) {
    val (label, icon, containerColor, contentColor) = when (status) {
        GpsSignalStatus.LOCKED_PRECISE -> Quad(
            "GPS",
            Icons.Outlined.GpsFixed,
            MoviClubTheme.colors.successContainer,
            MoviClubTheme.colors.success
        )

        GpsSignalStatus.SEARCHING, GpsSignalStatus.LOW_ACCURACY -> Quad(
            "GPS...",
            Icons.Outlined.GpsNotFixed,
            MoviClubTheme.colors.warningContainer,
            MoviClubTheme.colors.warning
        )

        GpsSignalStatus.PERMISSION_DENIED, GpsSignalStatus.PROVIDER_DISABLED -> Quad(
            "Sem GPS",
            Icons.Outlined.GpsOff,
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Surface(
        color = containerColor,
        shape = CircleShape
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(14.dp),
                tint = contentColor
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun OutdoorWorkoutContent(
    uiState: WorkoutActiveUiState,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ChronometerHeroBlock(
            activeDurationSec = uiState.activeDurationSec,
            isPaused = uiState.isPaused
        )

        if (uiState.modality == Modality.WALKING) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WorkoutMetric(
                    value = formatDistanceKm(uiState.distanceMeters),
                    label = "DISTÂNCIA (KM)",
                    modifier = Modifier.weight(1f)
                )
                WorkoutMetric(
                    value = "${uiState.steps}",
                    label = "PASSOS",
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WorkoutMetric(
                    value = formatPaceMinPerKm(uiState.averagePaceSecPerKm),
                    label = "RITMO (MIN/KM)",
                    modifier = Modifier.weight(1f)
                )
                WorkoutMetric(
                    value = formatCadence(uiState.steps, uiState.activeDurationSec),
                    label = "CADÊNCIA (PASSOS/MIN)",
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WorkoutMetric(
                    value = "${uiState.estimatedCaloriesKcal}",
                    label = "CALORIAS (KCAL)",
                    modifier = Modifier.weight(1f)
                )
                WorkoutMetric(
                    value = "+${uiState.estimatedPoints}",
                    label = "PONTOS (${formatMultiplier(uiState.modality)})",
                    highlightAccent = true,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            val speedKmh = (uiState.currentSpeedMps * 3.6f).coerceAtLeast(0f)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WorkoutMetric(
                    value = formatDistanceKm(uiState.distanceMeters),
                    label = "DISTÂNCIA (KM)",
                    modifier = Modifier.weight(1f)
                )
                WorkoutMetric(
                    value = formatPaceMinPerKm(uiState.averagePaceSecPerKm),
                    label = "PACE (MIN/KM)",
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WorkoutMetric(
                    value = String.format(PtBr, "%.1f", speedKmh),
                    label = "VELOCIDADE (KM/H)",
                    modifier = Modifier.weight(1f)
                )
                WorkoutMetric(
                    value = "${uiState.steps}",
                    label = "PASSOS",
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WorkoutMetric(
                    value = "${uiState.estimatedCaloriesKcal}",
                    label = "CALORIAS (KCAL)",
                    modifier = Modifier.weight(1f)
                )
                WorkoutMetric(
                    value = "+${uiState.estimatedPoints}",
                    label = "PONTOS (${formatMultiplier(uiState.modality)})",
                    highlightAccent = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Mapa ao vivo acompanhando a última coordenada coletada; marcadores de início/fim ficam apenas no resumo/detalhe.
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
                followCurrentLocation = true,
                showStartAndEndMarkers = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(RoundedCornerShape(20.dp))
            )
        }

        // Espaçamento extra no rodapé para que o mapa não fique encoberto pelo ActiveWorkoutBottomBar.
        Spacer(Modifier.height(104.dp))
    }
}

@Composable
private fun GymWorkoutContent(
    uiState: WorkoutActiveUiState,
    onAction: (WorkoutActiveAction) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "gym_top_telemetry") {
            GymTopTelemetryGrid(uiState = uiState)
        }

        if (uiState.gymExercises.isEmpty()) {
            item(key = "gym_empty") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Treino livre na academia",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Adicione exercícios abaixo para registrar séries, carga (kg) e repetições, ou continue apenas com o cronômetro ativo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            itemsIndexed(
                items = uiState.gymExercises,
                key = { index, ex -> "${ex.exerciseId}_$index" }
            ) { index, exercise ->
                val itemKey = "${exercise.exerciseId}_$index"
                val isExpanded = itemKey !in uiState.collapsedExerciseKeys
                HevyGymExerciseCard(
                    exercise = exercise,
                    isExpanded = isExpanded,
                    onToggleExpand = { onAction(WorkoutActiveAction.ToggleExerciseExpanded(itemKey)) },
                    onRemoveExercise = { onAction(WorkoutActiveAction.RemoveGymExercise(index)) },
                    onToggleSetComplete = { setIdx ->
                        onAction(WorkoutActiveAction.ToggleSetComplete(index, setIdx))
                    },
                    onUpdateSetWeight = { setIdx, weight ->
                        onAction(WorkoutActiveAction.UpdateSetWeight(index, setIdx, weight))
                    },
                    onUpdateSetReps = { setIdx, reps ->
                        onAction(WorkoutActiveAction.UpdateSetReps(index, setIdx, reps))
                    },
                    onAddSet = { onAction(WorkoutActiveAction.AddSet(index)) },
                    onRemoveSet = { setIdx -> onAction(WorkoutActiveAction.RemoveSet(index, setIdx)) }
                )
            }
        }

        item(key = "add_exercise_button") {
            OutlinedButton(
                onClick = { onAction(WorkoutActiveAction.OpenExercisePicker) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .height(50.dp),
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Adicionar Exercício",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun GymTopTelemetryGrid(
    uiState: WorkoutActiveUiState,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(
                width = 1.dp,
                color = if (uiState.isPaused) {
                    MoviClubTheme.colors.warning
                } else {
                    MaterialTheme.colorScheme.outline
                }
            ),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (uiState.isPaused) "TEMPO PAUSADO" else "TEMPO ATIVO",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatChronometer(uiState.activeDurationSec),
                        style = MoviClubTheme.telemetry.large.copy(
                            fontSize = 36.sp,
                            lineHeight = 40.sp
                        ),
                        color = if (uiState.isPaused) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }

                if (uiState.isPaused) {
                    PausedBadge()
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            WorkoutMetric(
                value = formatVolumeKg(uiState.totalVolumeKg),
                label = "VOLUME (KG)",
                modifier = Modifier.weight(1f)
            )
            WorkoutMetric(
                value = "${uiState.completedSetsCount}/${uiState.totalSetsCount}",
                label = "SÉRIES",
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            WorkoutMetric(
                value = "${uiState.estimatedCaloriesKcal}",
                label = "CALORIAS (KCAL)",
                modifier = Modifier.weight(1f)
            )
            WorkoutMetric(
                value = "+${uiState.estimatedPoints}",
                label = "PONTOS (${formatMultiplier(uiState.modality)})",
                highlightAccent = true,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ChronometerHeroBlock(
    activeDurationSec: Long,
    isPaused: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = formatChronometer(activeDurationSec),
            style = MoviClubTheme.telemetry.large.copy(
                fontSize = 52.sp,
                lineHeight = 56.sp
            ),
            color = if (isPaused) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onBackground
            },
            textAlign = TextAlign.Center
        )
        if (isPaused) {
            PausedBadge()
        }
    }
}

@Composable
private fun PausedBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = MoviClubTheme.colors.warningContainer,
        shape = CircleShape,
        border = BorderStroke(1.dp, MoviClubTheme.colors.warning.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Pause,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MoviClubTheme.colors.warning
            )
            Text(
                text = "PAUSADO",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MoviClubTheme.colors.warning
            )
        }
    }
}

/**
 * Barra inferior flutuante com gradiente vertical transparente-para-fundo para manter leitura
 * nítida dos botões de Pausar/Retomar e Finalizar sobre o mapa ou lista de exercícios.
 */
@Composable
private fun ActiveWorkoutBottomBar(
    isPaused: Boolean,
    isFinishing: Boolean,
    onTogglePause: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backgroundColor = MaterialTheme.colorScheme.background
    val fadeBrush = Brush.verticalGradient(
        0.0f to Color.Transparent,
        0.34f to backgroundColor.copy(alpha = 0.88f),
        0.68f to backgroundColor.copy(alpha = 0.98f),
        1.0f to backgroundColor
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(fadeBrush)
            .padding(start = 20.dp, end = 20.dp, top = 30.dp, bottom = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isPaused) {
                Button(
                    onClick = onTogglePause,
                    enabled = !isFinishing,
                    modifier = Modifier.weight(1f).height(56.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "RETOMAR",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onTogglePause,
                    enabled = !isFinishing,
                    modifier = Modifier.weight(1f).height(56.dp),
                    shape = CircleShape,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Pause,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "PAUSAR",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            Button(
                onClick = onFinish,
                enabled = !isFinishing,
                modifier = Modifier.weight(1f).height(56.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                if (isFinishing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onError
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "FINALIZAR",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun WorkoutActiveWalkingPreview() {
    MoviClubTheme {
        WorkoutActiveView(
            uiState = WorkoutActiveUiState(
                modality = Modality.WALKING,
                isPaused = true,
                elapsedSeconds = 1_320L,
                activeDurationSec = 1_140L,
                distanceMeters = 1_850.0,
                steps = 2_280,
                averagePaceSecPerKm = 616,
                gpsStatus = GpsSignalStatus.LOCKED_PRECISE,
                estimatedCaloriesKcal = 112,
                estimatedPoints = 65
            ),
            snackbarHostState = SnackbarHostState(),
            onAction = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun WorkoutActiveRunningPreview() {
    MoviClubTheme {
        WorkoutActiveView(
            uiState = WorkoutActiveUiState(
                modality = Modality.RUNNING,
                elapsedSeconds = 1_122L,
                activeDurationSec = 1_122L,
                distanceMeters = 3_420.0,
                steps = 4_120,
                currentSpeedMps = 3.2f,
                averagePaceSecPerKm = 328,
                gpsStatus = GpsSignalStatus.LOCKED_PRECISE,
                estimatedCaloriesKcal = 248,
                estimatedPoints = 215
            ),
            snackbarHostState = SnackbarHostState(),
            onAction = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun WorkoutActiveGymPreview() {
    MoviClubTheme {
        WorkoutActiveView(
            uiState = WorkoutActiveUiState(
                modality = Modality.GYM,
                routineName = "Treino A — Peito & Tríceps",
                elapsedSeconds = 1_540L,
                activeDurationSec = 1_540L,
                completedSetsCount = 2,
                totalSetsCount = 3,
                totalVolumeKg = 1_200.0,
                estimatedCaloriesKcal = 185,
                estimatedPoints = 190,
                gymExercises = listOf(
                    CompletedGymExercise(
                        exerciseId = "bench",
                        name = "Supino Reto com Barra",
                        primaryMuscle = "peito",
                        equipment = "barra",
                        sets = listOf(
                            GymSetEntry(1, 60.0, 10, true, 57.5, 10),
                            GymSetEntry(2, 60.0, 10, true, 57.5, 10),
                            GymSetEntry(3, 62.5, 8, false, 60.0, 8)
                        )
                    )
                )
            ),
            snackbarHostState = SnackbarHostState(),
            onAction = {}
        )
    }
}
