package com.moviclub.app.features.profile.preferences

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.profile.components.ProfileSwitchRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutPreferencesView(
    uiState: WorkoutPreferencesUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (WorkoutPreferencesAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val presets = when (uiState.weeklyGoalType) {
        WeeklyGoalType.WORKOUTS_COUNT -> GameRules.WEEKLY_WORKOUTS_PRESETS
        WeeklyGoalType.POINTS -> GameRules.WEEKLY_POINTS_PRESETS
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        text = "Metas e Preferências",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "META SEMANAL",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        text = "Defina seu objetivo de segunda a domingo",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GoalTypeSelectorCard(
                        title = "Treinos/semana",
                        subtitle = "Por frequência",
                        icon = Icons.Outlined.CalendarToday,
                        selected = uiState.weeklyGoalType == WeeklyGoalType.WORKOUTS_COUNT,
                        onClick = {
                            onAction(WorkoutPreferencesAction.GoalTypeSelected(WeeklyGoalType.WORKOUTS_COUNT))
                        },
                        modifier = Modifier.weight(1f)
                    )
                    GoalTypeSelectorCard(
                        title = "Pontos/semana",
                        subtitle = "Por volume",
                        icon = Icons.Outlined.Bolt,
                        selected = uiState.weeklyGoalType == WeeklyGoalType.POINTS,
                        onClick = {
                            onAction(WorkoutPreferencesAction.GoalTypeSelected(WeeklyGoalType.POINTS))
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (uiState.weeklyGoalType == WeeklyGoalType.WORKOUTS_COUNT) {
                            "Quantos treinos por semana?"
                        } else {
                            "Quantos pontos por semana?"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )

                    presets.chunked(3).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowItems.forEach { preset ->
                                val isSelected = preset == uiState.weeklyGoalTarget
                                val label = when (uiState.weeklyGoalType) {
                                    WeeklyGoalType.WORKOUTS_COUNT -> "${preset}x"
                                    WeeklyGoalType.POINTS -> "$preset pts"
                                }
                                Card(
                                    onClick = {
                                        onAction(WorkoutPreferencesAction.GoalTargetSelected(preset))
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        }
                                    ),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isSelected) {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        }
                                    ),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MoviClubTheme.telemetry.medium,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 16.dp, horizontal = 8.dp)
                                    )
                                }
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                WeeklyBonusBanner(alreadyClaimed = uiState.isWeeklyBonusAlreadyClaimedThisWeek)
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "PREFERÊNCIAS DE GRAVAÇÃO",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        ProfileSwitchRow(
                            title = "Vibração nos controles",
                            subtitle = "Feedback tátil ao iniciar, pausar e finalizar treinos",
                            leadingIcon = Icons.Outlined.Vibration,
                            checked = uiState.workoutFeedbackHaptics,
                            onCheckedChange = { enabled ->
                                onAction(WorkoutPreferencesAction.ToggleFeedbackHaptics(enabled))
                            }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outline
                        )
                        ProfileSwitchRow(
                            title = "Manter tela ligada na gravação",
                            subtitle = "Evita que o visor apague enquanto acompanha o treino",
                            leadingIcon = Icons.Outlined.LightMode,
                            checked = uiState.keepScreenOn,
                            onCheckedChange = { enabled ->
                                onAction(WorkoutPreferencesAction.ToggleKeepScreenOn(enabled))
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun GoalTypeSelectorCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WeeklyBonusBanner(alreadyClaimed: Boolean) {
    val containerColor = if (alreadyClaimed) {
        MoviClubTheme.colors.successContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val contentColor = if (alreadyClaimed) {
        MoviClubTheme.colors.success
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.25f)),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = if (alreadyClaimed) {
                    Icons.Outlined.CheckCircle
                } else {
                    Icons.Outlined.EmojiEvents
                },
                contentDescription = null,
                tint = contentColor
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (alreadyClaimed) {
                        "Bônus de +${GameRules.WEEKLY_GOAL_BONUS_POINTS} pts já garantido esta semana"
                    } else {
                        "+${GameRules.WEEKLY_GOAL_BONUS_POINTS} pts de bônus semanal"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
                Text(
                    text = if (alreadyClaimed) {
                        "Alterar sua meta agora ajusta o objetivo visual, mas o bônus semanal é concedido no máximo 1 vez por semana."
                    } else {
                        "Ao atingir 100% da meta de segunda a domingo, você recebe +${GameRules.WEEKLY_GOAL_BONUS_POINTS} pontos extras no ranking mensal."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun WorkoutPreferencesViewPreview() {
    MoviClubTheme {
        WorkoutPreferencesView(
            uiState = WorkoutPreferencesUiState(
                weeklyGoalType = WeeklyGoalType.WORKOUTS_COUNT,
                weeklyGoalTarget = 4,
                isWeeklyBonusAlreadyClaimedThisWeek = false,
                workoutFeedbackHaptics = true,
                keepScreenOn = true
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onAction = {},
            onNavigateBack = {}
        )
    }
}
