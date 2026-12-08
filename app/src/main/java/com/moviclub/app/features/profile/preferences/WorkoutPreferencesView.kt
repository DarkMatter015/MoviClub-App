package com.moviclub.app.features.profile.preferences

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.profile.components.ProfileSubScreenScaffold
import com.moviclub.app.features.profile.components.ProfileSwitchOption

@Composable
fun WorkoutPreferencesView(
    uiState: WorkoutPreferencesUiState,
    onAction: (WorkoutPreferencesAction) -> Unit,
    modifier: Modifier = Modifier
) {
    ProfileSubScreenScaffold(
        title = "Metas e Preferências",
        onNavigateBack = { onAction(WorkoutPreferencesAction.Back) },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            WeeklyGoalCard(uiState = uiState, onAction = onAction)

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Durante a gravação", style = MaterialTheme.typography.titleLarge)

                ProfileSwitchOption(
                    title = "Vibração ao iniciar e pausar",
                    subtitle = "Retorno tátil nos controles do treino ativo",
                    icon = Icons.Outlined.Vibration,
                    checked = uiState.hapticsEnabled,
                    onCheckedChange = { onAction(WorkoutPreferencesAction.ToggleHaptics(it)) }
                )

                ProfileSwitchOption(
                    title = "Avisos sonoros",
                    subtitle = "Sinal discreto ao iniciar, pausar ou concluir",
                    icon = Icons.AutoMirrored.Outlined.VolumeUp,
                    checked = uiState.soundAlertsEnabled,
                    onCheckedChange = { onAction(WorkoutPreferencesAction.ToggleSoundAlerts(it)) }
                )

                ProfileSwitchOption(
                    title = "Manter tela ligada",
                    subtitle = "Evita o bloqueio automático durante a gravação",
                    icon = Icons.Outlined.LightMode,
                    checked = uiState.keepScreenOn,
                    onCheckedChange = { onAction(WorkoutPreferencesAction.ToggleKeepScreenOn(it)) }
                )
            }
        }
    }
}

@Composable
private fun WeeklyGoalCard(
    uiState: WorkoutPreferencesUiState,
    onAction: (WorkoutPreferencesAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val summaryText = when (uiState.goalType) {
        WeeklyGoalType.WORKOUTS_COUNT -> "${uiState.weeklyGoalTarget} treinos por semana"
        WeeklyGoalType.POINTS -> "${uiState.weeklyGoalTarget} pontos por semana"
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "META SEMANAL",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Ao concluir 100% da meta (seg a dom), você ganha +100 pts de bônus.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                WeeklyGoalType.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = option == uiState.goalType,
                        onClick = { onAction(WorkoutPreferencesAction.SelectGoalType(option)) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = WeeklyGoalType.entries.size
                        ),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primary,
                            activeContentColor = MaterialTheme.colorScheme.onPrimary,
                            activeBorderColor = MaterialTheme.colorScheme.primary,
                            inactiveBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        icon = {}
                    ) {
                        Text(option.displayName)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                uiState.targetOptions.forEach { target ->
                    val label = when (uiState.goalType) {
                        WeeklyGoalType.WORKOUTS_COUNT -> "${target}x"
                        WeeklyGoalType.POINTS -> "$target"
                    }
                    FilterChip(
                        selected = target == uiState.weeklyGoalTarget,
                        onClick = { onAction(WorkoutPreferencesAction.SelectGoalTarget(target)) },
                        label = {
                            Text(
                                text = label,
                                style = MoviClubTheme.telemetry.medium
                            )
                        },
                        shape = CircleShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondary,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun WorkoutPreferencesViewPreview() {
    MoviClubTheme {
        WorkoutPreferencesView(
            uiState = WorkoutPreferencesUiState(),
            onAction = {}
        )
    }
}
