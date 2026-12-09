package com.moviclub.app.features.workout.summary

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.moviclub.app.core.designsystem.components.OsmRouteMapView
import com.moviclub.app.core.domain.model.CompletedGymExercise
import com.moviclub.app.core.domain.model.GymSetEntry
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.SyncStatus
import com.moviclub.app.core.domain.model.Workout
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.workout.components.CompletedGymExercisesSection
import com.moviclub.app.features.workout.components.WorkoutMetric
import com.moviclub.app.features.workout.components.computePaceSecPerKm
import com.moviclub.app.features.workout.components.countPerformedExercises
import com.moviclub.app.features.workout.components.formatAverageSpeedKmh
import com.moviclub.app.features.workout.components.formatCadence
import com.moviclub.app.features.workout.components.formatDistanceKm
import com.moviclub.app.features.workout.components.formatHumanDuration
import com.moviclub.app.features.workout.components.formatMultiplier
import com.moviclub.app.features.workout.components.formatPaceMinPerKm
import com.moviclub.app.features.workout.components.formatVolumeKg

/**
 * Tela de resumo exibida imediatamente após finalizar um treino.
 *
 * Destaca os pontos e bônus semanal conquistados, informa prontidão de sincronização,
 * exibe mapa/métricas ou breakdown de academia, permite editar a descrição e oferece
 * compartilhamento no feed ou retorno à aba Treinos.
 */
@Composable
fun WorkoutSummaryView(
    uiState: WorkoutSummaryUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (WorkoutSummaryAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                // Eleva o snackbar acima dos dois botões empilhados na barra inferior fixa.
                modifier = if (uiState.workout != null) Modifier.padding(bottom = 148.dp) else Modifier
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

            uiState.workout == null -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Treino não encontrado",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Button(
                            onClick = { onAction(WorkoutSummaryAction.ConfirmDone) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text("Voltar")
                        }
                    }
                }
            }

            else -> {
                val workout = uiState.workout
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 168.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        AchievementHeroCard(workout = workout)

                        SyncReadinessBanner(isOnline = uiState.isOnline)

                        SummaryMetricsGrid(workout = workout)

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
                                        .height(210.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                )
                            }
                        }

                        if (workout.modality == Modality.GYM && workout.gymExercises.isNotEmpty()) {
                            CompletedGymExercisesSection(exercises = workout.gymExercises)
                        }

                        DescriptionCard(
                            description = uiState.description,
                            onDescriptionChange = { onAction(WorkoutSummaryAction.UpdateDescription(it)) }
                        )
                    }

                    // Barra inferior fixa com gradiente transparente sobre o conteúdo rolável.
                    SummaryBottomActions(
                        isSubmitting = uiState.isSubmitting,
                        onShareToFeed = { onAction(WorkoutSummaryAction.ShareToFeed) },
                        onDone = { onAction(WorkoutSummaryAction.ConfirmDone) },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }
}

@Composable
private fun AchievementHeroCard(workout: Workout) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = CircleShape
            ) {
                Text(
                    text = "${workout.modality.displayName.uppercase()} • ${formatMultiplier(workout.modality)}",
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }

            Text(
                text = "Treino concluído!",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Text(
                text = "+${workout.points} PTS",
                style = MoviClubTheme.telemetry.large.copy(
                    fontSize = 40.sp,
                    lineHeight = 44.sp
                ),
                color = MaterialTheme.colorScheme.secondary
            )

            if (workout.weeklyBonusAwarded > 0) {
                Surface(
                    color = MoviClubTheme.colors.successContainer,
                    shape = CircleShape
                ) {
                    Text(
                        text = "+${workout.weeklyBonusAwarded} PTS Bônus Semanal",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MoviClubTheme.colors.success
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncReadinessBanner(isOnline: Boolean) {
    val (bg, fg, icon, text) = if (isOnline) {
        listOf(
            MoviClubTheme.colors.successContainer,
            MoviClubTheme.colors.success,
            Icons.Outlined.CloudDone,
            "Pronto para sincronizar com seu ranking e amigos"
        )
    } else {
        listOf(
            MoviClubTheme.colors.warningContainer,
            MoviClubTheme.colors.warning,
            Icons.Outlined.CloudOff,
            "Salvo offline — será enviado quando houver internet"
        )
    }

    @Suppress("UNCHECKED_CAST")
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = bg as androidx.compose.ui.graphics.Color,
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon as androidx.compose.ui.graphics.vector.ImageVector,
                contentDescription = null,
                tint = fg as androidx.compose.ui.graphics.Color,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text as String,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = fg
            )
        }
    }
}

@Composable
private fun SummaryMetricsGrid(workout: Workout) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (workout.modality) {
            Modality.WALKING -> {
                val paceSec = computePaceSecPerKm(workout.activeDurationSec, workout.distanceMeters)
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
                        value = formatPaceMinPerKm(paceSec),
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
                val paceSec = computePaceSecPerKm(workout.activeDurationSec, workout.distanceMeters)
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
                        value = formatPaceMinPerKm(paceSec),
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
private fun DescriptionCard(
    description: String,
    onDescriptionChange: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = description,
                onValueChange = onDescriptionChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Descrição do treino (opcional)") },
                placeholder = { Text("Como você se sentiu hoje?") },
                maxLines = 3,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                )
            )
            Text(
                text = "${description.length}/${WorkoutSummaryUiState.MAX_DESCRIPTION_LENGTH}",
                modifier = Modifier.fillMaxWidth(),
                style = MoviClubTheme.telemetry.small,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End
            )
        }
    }
}

@Composable
private fun SummaryBottomActions(
    isSubmitting: Boolean,
    onShareToFeed: () -> Unit,
    onDone: () -> Unit,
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
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onShareToFeed,
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                )
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Compartilhar no Feed", fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = onDone,
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Text("Concluir", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun WorkoutSummaryGymPreview() {
    MoviClubTheme {
        WorkoutSummaryView(
            uiState = WorkoutSummaryUiState(
                isLoading = false,
                workout = Workout(
                    id = "w1",
                    modality = Modality.GYM,
                    durationSeconds = 2_820,
                    distanceMeters = 0.0,
                    averageIntensity = 2.2,
                    points = 195,
                    weeklyBonusAwarded = 100,
                    caloriesKcal = 240,
                    syncStatus = SyncStatus.PENDING,
                    gymExercises = listOf(
                        CompletedGymExercise(
                            exerciseId = "bench",
                            name = "Supino Reto com Barra",
                            primaryMuscle = "peito",
                            sets = listOf(
                                GymSetEntry(1, 60.0, 10, true),
                                GymSetEntry(2, 60.0, 10, true)
                            )
                        )
                    )
                )
            ),
            snackbarHostState = SnackbarHostState(),
            onAction = {}
        )
    }
}
