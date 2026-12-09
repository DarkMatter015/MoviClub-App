package com.moviclub.app.features.home

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.SyncProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.SyncStatus
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.domain.model.Workout
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.home.components.ActiveFriendsSection
import com.moviclub.app.features.home.components.HomeTopBar
import com.moviclub.app.features.home.components.LastWorkoutCard
import com.moviclub.app.features.home.components.RankingStatusCard
import com.moviclub.app.features.home.components.SectionHeading
import com.moviclub.app.features.home.components.StartWorkoutHeroCard
import com.moviclub.app.features.home.components.WeeklyProgressCard
import com.moviclub.app.features.home.components.buildHomeHeroCopy

/**
 * Tela principal da Home exibindo status de nuvem, card herói de início rápido,
 * progresso semanal, posição na liga, amigos ativos hoje e último treino registrado.
 */
@Composable
fun HomeView(
    uiState: HomeUiState,
    onAction: (HomeAction) -> Unit,
    modifier: Modifier = Modifier
) {
    if (uiState.showSyncStatusModal) {
        SyncStatusDialog(
            uiState = uiState,
            onRetrySync = { onAction(HomeAction.RetrySyncClicked) },
            onDismiss = { onAction(HomeAction.DismissSyncStatusModal) }
        )
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item(key = "top_bar") {
            HomeTopBar(
                firstName = uiState.firstName,
                streakDays = uiState.effectiveStreak,
                trainedToday = uiState.trainedToday,
                syncStatus = uiState.syncStatus,
                pendingSyncCount = uiState.pendingSyncCount,
                failedSyncCount = uiState.failedSyncCount,
                onSyncClick = { onAction(HomeAction.OpenSyncStatusModal) }
            )
        }

        item(key = "hero_start_workout") {
            val heroColors = MoviClubTheme.colors
            val (heroHeadline, heroSubtitle) = buildHomeHeroCopy(uiState)
            // Sobrepõe tokens `primary`/`onPrimary` localmente para preservar o contraste fixo do card herói
            // nos temas claro e escuro sem duplicar variantes dentro do StartWorkoutHeroCard.
            MaterialTheme(
                colorScheme = MaterialTheme.colorScheme.copy(
                    primary = heroColors.heroSurface,
                    onPrimary = heroColors.onHeroSurface
                )
            ) {
                StartWorkoutHeroCard(
                    headline = heroHeadline,
                    subtitle = heroSubtitle,
                    onStartWorkoutClick = { onAction(HomeAction.OpenTraining) },
                    onQuickSelectModality = { modality -> onAction(HomeAction.QuickStartWorkout(modality)) },
                    modifier = Modifier.border(
                        width = 1.dp,
                        color = heroColors.heroBorder,
                        shape = RoundedCornerShape(20.dp)
                    )
                )
            }
        }

        item(key = "weekly_progress") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeading(eyebrow = "CONSTÂNCIA", title = "Sua semana")
                WeeklyProgressCard(
                    pointsToday = uiState.pointsToday,
                    activeMinutesToday = uiState.activeMinutesToday,
                    goalType = uiState.weeklyGoalType,
                    weeklyCompleted = uiState.weeklyCurrentProgress,
                    weeklyTarget = uiState.weeklyGoalTarget,
                    weeklyProgress = uiState.weeklyProgressFraction,
                    isGoalCompleted = uiState.isWeeklyGoalCompleted,
                    weekDays = uiState.weekDays
                )
            }
        }

        item(key = "ranking_status") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeading(eyebrow = "CLASSIFICAÇÃO", title = "Seu lugar no clube")
                RankingStatusCard(
                    ranking = uiState.ranking,
                    isOffline = uiState.isOffline,
                    cachedAtLabel = uiState.cachedAtTimeLabel,
                    onClick = { onAction(HomeAction.OpenRanking) }
                )
            }
        }

        item(key = "active_friends") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeading(eyebrow = "COMUNIDADE", title = "Amigos hoje")
                ActiveFriendsSection(
                    friends = uiState.friendsTrainedToday,
                    isOffline = uiState.isOffline,
                    cachedAtLabel = uiState.cachedAtTimeLabel,
                    onClick = { onAction(HomeAction.OpenFriends) }
                )
            }
        }

        item(key = "last_workout") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeading(eyebrow = "ATIVIDADE RECENTE", title = "Último treino")
                LastWorkoutCard(
                    workout = uiState.lastWorkout,
                    onClickWorkout = { id -> onAction(HomeAction.OpenWorkoutDetail(id)) }
                )
            }
        }
    }
}

/**
 * Modal de diagnóstico rápido da fila de sincronização exibido ao tocar no ícone de nuvem da [HomeTopBar].
 * Permite inspecionar pendências/erros e reenviar treinos falhos ou aguardando envio quando online.
 */
@Composable
private fun SyncStatusDialog(
    uiState: HomeUiState,
    onRetrySync: () -> Unit,
    onDismiss: () -> Unit
) {
    val icon = when (uiState.syncStatus) {
        HomeSyncDisplayStatus.SYNCED -> Icons.Outlined.CloudDone
        HomeSyncDisplayStatus.SYNCING -> Icons.Outlined.CloudSync
        HomeSyncDisplayStatus.OFFLINE -> Icons.Outlined.CloudOff
        HomeSyncDisplayStatus.PENDING -> Icons.Outlined.CloudUpload
        HomeSyncDisplayStatus.ERROR -> Icons.Outlined.SyncProblem
    }
    val containerColor = when (uiState.syncStatus) {
        HomeSyncDisplayStatus.SYNCED -> MoviClubTheme.colors.successContainer
        HomeSyncDisplayStatus.SYNCING -> MaterialTheme.colorScheme.secondaryContainer
        HomeSyncDisplayStatus.OFFLINE -> if (uiState.pendingSyncCount > 0) {
            MoviClubTheme.colors.warningContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        }
        HomeSyncDisplayStatus.PENDING -> MoviClubTheme.colors.warningContainer
        HomeSyncDisplayStatus.ERROR -> MaterialTheme.colorScheme.errorContainer
    }
    val iconTint = when (uiState.syncStatus) {
        HomeSyncDisplayStatus.SYNCED -> MoviClubTheme.colors.success
        HomeSyncDisplayStatus.SYNCING -> MaterialTheme.colorScheme.secondary
        HomeSyncDisplayStatus.OFFLINE -> if (uiState.pendingSyncCount > 0) {
            MoviClubTheme.colors.warning
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        }
        HomeSyncDisplayStatus.PENDING -> MoviClubTheme.colors.warning
        HomeSyncDisplayStatus.ERROR -> MaterialTheme.colorScheme.error
    }
    val title = when (uiState.syncStatus) {
        HomeSyncDisplayStatus.SYNCED -> "Tudo sincronizado"
        HomeSyncDisplayStatus.SYNCING -> "Sincronizando treinos"
        HomeSyncDisplayStatus.OFFLINE -> "Sem conexão no momento"
        HomeSyncDisplayStatus.PENDING -> "Treinos aguardando envio"
        HomeSyncDisplayStatus.ERROR -> "Falha ao sincronizar"
    }
    val description = when (uiState.syncStatus) {
        HomeSyncDisplayStatus.SYNCED ->
            "Todos os seus treinos estão salvos com segurança na nuvem."
        HomeSyncDisplayStatus.SYNCING ->
            if (uiState.pendingSyncCount > 0) {
                "Enviando ${uiState.pendingSyncCount} treino(s) para a nuvem agora."
            } else {
                "Atualizando seus treinos na nuvem."
            }
        HomeSyncDisplayStatus.OFFLINE ->
            if (uiState.pendingSyncCount > 0 || uiState.failedSyncCount > 0) {
                val count = uiState.pendingSyncCount.coerceAtLeast(uiState.failedSyncCount)
                "Você tem $count treino(s) salvo(s) neste aparelho. Eles serão enviados automaticamente quando a internet voltar."
            } else {
                "Você está offline. Seus novos treinos serão salvos no aparelho e enviados quando houver conexão."
            }
        HomeSyncDisplayStatus.PENDING ->
            "Você tem ${uiState.pendingSyncCount} treino(s) na fila aguardando envio para a nuvem."
        HomeSyncDisplayStatus.ERROR -> {
            val count = uiState.failedSyncCount.coerceAtLeast(uiState.pendingSyncCount)
            "Não foi possível enviar $count treino(s) para a nuvem."
        }
    }
    val canRetry = !uiState.isOffline &&
        (uiState.pendingSyncCount > 0 || uiState.failedSyncCount > 0) &&
        !uiState.isSyncing

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        icon = {
            Surface(
                color = containerColor,
                shape = CircleShape
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier
                        .padding(12.dp)
                        .size(26.dp)
                )
            }
        },
        title = { Text(text = title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = description)
                uiState.syncErrorMessage?.takeIf { it.isNotBlank() }?.let { errorMessage ->
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (uiState.syncStatus == HomeSyncDisplayStatus.ERROR) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                uiState.lastWorkoutSyncLabel?.let { lastSync ->
                    Text(
                        text = "Última sincronização: $lastSync",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            if (canRetry) {
                TextButton(onClick = onRetrySync) {
                    Text(
                        text = if (uiState.syncStatus == HomeSyncDisplayStatus.ERROR) {
                            "Tentar novamente"
                        } else {
                            "Sincronizar agora"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        }
    )
}

@Preview(showBackground = true, heightDp = 1250)
@Composable
private fun HomeViewActivePreview() {
    MoviClubTheme {
        HomeView(
            uiState = HomeUiState(
                firstName = "Allan",
                effectiveStreak = 6,
                trainedToday = true,
                pendingSyncCount = 1,
                pointsToday = 145,
                activeMinutesToday = 42,
                weeklyGoalType = WeeklyGoalType.WORKOUTS_COUNT,
                weeklyCurrentProgress = 2,
                weeklyGoalTarget = 4,
                weekDays = listOf(
                    WeekDayStatus("S", hasWorkout = true, isToday = false),
                    WeekDayStatus("T", hasWorkout = false, isToday = false),
                    WeekDayStatus("Q", hasWorkout = true, isToday = true),
                    WeekDayStatus("Q", hasWorkout = false, isToday = false),
                    WeekDayStatus("S", hasWorkout = false, isToday = false),
                    WeekDayStatus("S", hasWorkout = false, isToday = false),
                    WeekDayStatus("D", hasWorkout = false, isToday = false)
                ),
                ranking = RankingSnapshotUi(League.SILVER, currentMonthPoints = 620, position = 4, pointsToNextPosition = 85),
                friendsTrainedToday = listOf(
                    ActiveFriendSummary("1", "Ana Paula"),
                    ActiveFriendSummary("2", "Lucas Lima"),
                    ActiveFriendSummary("3", "Bruno Costa"),
                    ActiveFriendSummary("4", "Carla Souza")
                ),
                lastWorkout = Workout(
                    id = "w1",
                    modality = Modality.RUNNING,
                    durationSeconds = 2_520,
                    distanceMeters = 5_200.0,
                    averageIntensity = 3.1,
                    startedAt = 1_764_669_600_000,
                    description = "Corrida no parque",
                    points = 145,
                    syncStatus = SyncStatus.PENDING
                )
            ),
            onAction = {}
        )
    }
}

@Preview(showBackground = true, heightDp = 1150)
@Composable
private fun HomeViewEmptyOfflinePreview() {
    MoviClubTheme {
        HomeView(
            uiState = HomeUiState(
                isOffline = true,
                cachedAtTimeLabel = "11:30"
            ),
            onAction = {}
        )
    }
}

@Preview(showBackground = true, heightDp = 1250)
@Composable
private fun HomeViewDarkPreview() {
    MoviClubTheme(darkTheme = true) {
        HomeView(
            uiState = HomeUiState(
                firstName = "Allan",
                effectiveStreak = 6,
                trainedToday = true,
                pendingSyncCount = 1,
                pointsToday = 145,
                activeMinutesToday = 42,
                weeklyGoalType = WeeklyGoalType.WORKOUTS_COUNT,
                weeklyCurrentProgress = 2,
                weeklyGoalTarget = 4,
                weekDays = listOf(
                    WeekDayStatus("S", hasWorkout = true, isToday = false),
                    WeekDayStatus("T", hasWorkout = false, isToday = false),
                    WeekDayStatus("Q", hasWorkout = true, isToday = true),
                    WeekDayStatus("Q", hasWorkout = false, isToday = false),
                    WeekDayStatus("S", hasWorkout = false, isToday = false),
                    WeekDayStatus("S", hasWorkout = false, isToday = false),
                    WeekDayStatus("D", hasWorkout = false, isToday = false)
                ),
                ranking = RankingSnapshotUi(League.SILVER, currentMonthPoints = 620, position = 4, pointsToNextPosition = 85),
                friendsTrainedToday = listOf(
                    ActiveFriendSummary("1", "Ana Paula"),
                    ActiveFriendSummary("2", "Lucas Lima")
                )
            ),
            onAction = {}
        )
    }
}