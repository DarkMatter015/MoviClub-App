package com.moviclub.app.features.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.home.components.SectionHeading

@Composable
fun HomeView(
    uiState: HomeUiState,
    onStartWorkout: (Modality) -> Unit,
    onOpenTraining: () -> Unit,
    onOpenSyncQueue: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "MOVICLUB",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Olá, ${uiState.firstName}.",
                    style = MaterialTheme.typography.headlineMedium
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (uiState.pendingSyncCount > 0) {
                    Text(
                        text = "${uiState.pendingSyncCount} pendente(s)",
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onOpenSyncQueue)
                            .background(MoviClubTheme.colors.warning.copy(alpha = 0.14f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        color = MoviClubTheme.colors.warning,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                val streakModifier = if (uiState.trainedToday) {
                    Modifier
                        .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                } else {
                    Modifier
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .background(MaterialTheme.colorScheme.surface, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                }
                Text(
                    text = "🔥 ${uiState.effectiveStreak} ${if (uiState.effectiveStreak == 1) "dia" else "dias"}",
                    modifier = streakModifier,
                    color = if (uiState.trainedToday) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    "HOJE É UM BOM DIA\nPARA IR MAIS LONGE.",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Black
                )
                Text(
                    "Cada treino conta. O próximo começa com você.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                )
                Button(
                    onClick = onOpenTraining,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Text("COMEÇAR TREINO", fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Modality.entries.forEach { modality ->
                        OutlinedButton(
                            onClick = { onStartWorkout(modality) },
                            modifier = Modifier.weight(1f),
                            shape = CircleShape,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.35f)
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Text(
                                modality.displayName,
                                maxLines = 1,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeading(eyebrow = "CONSTÂNCIA", title = "Sua semana")
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val progressText = when (uiState.weeklyGoalType) {
                        WeeklyGoalType.WORKOUTS_COUNT ->
                            "${uiState.weeklyCurrentProgress} de ${uiState.weeklyGoalTarget} treinos"
                        WeeklyGoalType.POINTS ->
                            "${uiState.weeklyCurrentProgress} de ${uiState.weeklyGoalTarget} pts"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(progressText, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (uiState.isWeeklyGoalCompleted) {
                                "Meta concluída! +${GameRules.WEEKLY_GOAL_BONUS_POINTS} pts"
                            } else {
                                "+${GameRules.WEEKLY_GOAL_BONUS_POINTS} pts de bônus"
                            },
                            color = if (uiState.isWeeklyGoalCompleted) {
                                MoviClubTheme.colors.success
                            } else {
                                MaterialTheme.colorScheme.secondary
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    LinearProgressIndicator(
                        progress = { uiState.weeklyProgressFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp),
                        color = if (uiState.isWeeklyGoalCompleted) {
                            MoviClubTheme.colors.success
                        } else {
                            MaterialTheme.colorScheme.secondary
                        },
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Text(
                        text = if (uiState.weeklyCurrentProgress == 0) {
                            "Sua meta semanal começa com o primeiro movimento."
                        } else if (uiState.isWeeklyGoalCompleted) {
                            "Parabéns! Bônus semanal garantido no ranking mensal."
                        } else {
                            "Continue no ritmo para destravar +${GameRules.WEEKLY_GOAL_BONUS_POINTS} pts esta semana."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeading(eyebrow = "CLASSIFICAÇÃO", title = "Seu lugar no clube")
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "LIGA ${uiState.currentLeague.displayName.uppercase()}",
                            color = MaterialTheme.colorScheme.secondary,
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = if (uiState.currentMonthPoints > 0) {
                                "${uiState.currentMonthPoints} pts neste mês"
                            } else {
                                "A temporada está aberta."
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (uiState.currentMonthPoints > 0) {
                                "Continue somando pontos para subir de liga."
                            } else {
                                "Treine para entrar no ranking."
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = if (uiState.currentMonthPoints > 0) "${uiState.currentMonthPoints}" else "—",
                        style = MoviClubTheme.telemetry.large,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Preview(showBackground = true)
@Composable
private fun HomeViewPreview() {
    MoviClubTheme {
        HomeView(
            uiState = HomeUiState(
                firstName = "Lucas",
                effectiveStreak = 4,
                trainedToday = true,
                weeklyGoalType = WeeklyGoalType.WORKOUTS_COUNT,
                weeklyGoalTarget = 3,
                weeklyCurrentProgress = 2,
                currentLeague = League.SILVER,
                currentMonthPoints = 620
            ),
            onStartWorkout = {},
            onOpenTraining = {}
        )
    }
}
