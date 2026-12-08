package com.moviclub.app.features.profile.sync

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.SyncStatus
import com.moviclub.app.core.domain.model.Workout
import com.moviclub.app.core.theme.MoviClubTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DateTimeDisplayFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SyncQueueView(
    uiState: SyncQueueUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (SyncQueueAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                        text = "Sincronização Offline",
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
        },
        bottomBar = {
            SyncQueueFooterBar(
                uiState = uiState,
                onSyncNowClick = { onAction(SyncQueueAction.SyncNowClicked) }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "connectivity_banner") {
                ConnectivityBanner(isOnline = uiState.isOnline)
            }

            if (uiState.items.isEmpty()) {
                item(key = "empty_queue") {
                    EmptySyncQueueCard()
                }
            } else {
                item(key = "queue_header") {
                    Text(
                        text = "FILA DE ENVIO (${uiState.items.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                items(
                    items = uiState.items,
                    key = { it.id }
                ) { workout ->
                    SyncQueueWorkoutCard(
                        workout = workout,
                        onClick = { onAction(SyncQueueAction.WorkoutClicked(workout.id)) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ConnectivityBanner(isOnline: Boolean) {
    val containerColor = if (isOnline) {
        MoviClubTheme.colors.successContainer
    } else {
        MoviClubTheme.colors.warningContainer
    }
    val accentColor = if (isOnline) {
        MoviClubTheme.colors.success
    } else {
        MoviClubTheme.colors.warning
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.3f)),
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
                imageVector = if (isOnline) Icons.Outlined.CloudDone else Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = accentColor
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isOnline) {
                        "Online — Conectado ao Firebase"
                    } else {
                        "Offline — Salvando localmente"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = accentColor,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isOnline) {
                        "Treinos na fila podem ser enviados agora ou automaticamente em segundo plano."
                    } else {
                        "Seus treinos estão seguros no aparelho e serão sincronizados assim que a rede voltar."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun EmptySyncQueueCard() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(MoviClubTheme.colors.successContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = MoviClubTheme.colors.success,
                    modifier = Modifier.size(30.dp)
                )
            }
            Text(
                text = "Tudo sincronizado!",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "Não há treinos pendentes ou com falha aguardando envio para a nuvem.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SyncQueueWorkoutCard(
    workout: Workout,
    onClick: () -> Unit
) {
    val modalityIcon = when (workout.modality) {
        Modality.WALKING -> Icons.AutoMirrored.Outlined.DirectionsWalk
        Modality.RUNNING -> Icons.AutoMirrored.Outlined.DirectionsRun
        Modality.GYM -> Icons.Outlined.FitnessCenter
    }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = modalityIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = workout.modality.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = formatEpochMillis(workout.startedAt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "+${workout.totalAwardedPoints} pts",
                        style = MoviClubTheme.telemetry.medium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    SyncStatusChip(status = workout.syncStatus)
                }
            }

            if (workout.syncAttempts > 0 || !workout.lastSyncError.isNullOrBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (workout.syncAttempts > 0) {
                        Text(
                            text = "Tentativas de envio: ${workout.syncAttempts}",
                            style = MoviClubTheme.telemetry.small,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!workout.lastSyncError.isNullOrBlank()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = workout.lastSyncError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncStatusChip(status: SyncStatus) {
    val (label, bg, fg) = when (status) {
        SyncStatus.PENDING -> Triple(
            "Pendente",
            MoviClubTheme.colors.warningContainer,
            MoviClubTheme.colors.warning
        )
        SyncStatus.SYNCING -> Triple(
            "Enviando...",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
        SyncStatus.FAILED -> Triple(
            "Falhou",
            MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
            MaterialTheme.colorScheme.error
        )
        SyncStatus.SYNCED -> Triple(
            "Sincronizado",
            MoviClubTheme.colors.successContainer,
            MoviClubTheme.colors.success
        )
    }

    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = fg,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .background(bg, CircleShape)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

@Composable
private fun SyncQueueFooterBar(
    uiState: SyncQueueUiState,
    onSyncNowClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = onSyncNowClick,
                enabled = uiState.canSyncNow,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                )
            ) {
                if (uiState.isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onSecondary
                    )
                    Spacer(modifier = Modifier.size(10.dp))
                    Text(
                        text = "Sincronizando...",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = "Sincronizar Agora",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            val footerText = if (uiState.lastSyncMillis > 0L) {
                "Última sincronização bem-sucedida: ${formatEpochMillis(uiState.lastSyncMillis)}"
            } else {
                "Nenhuma sincronização registrada ainda."
            }
            Text(
                text = footerText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatEpochMillis(epochMillis: Long): String {
    if (epochMillis <= 0L) return "—"
    return Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeDisplayFormatter)
}

@Preview(showBackground = true)
@Composable
private fun SyncQueueViewPreview() {
    MoviClubTheme {
        SyncQueueView(
            uiState = SyncQueueUiState(
                isOnline = true,
                isSyncing = false,
                lastSyncMillis = 1_765_140_000_000L,
                items = listOf(
                    Workout(
                        id = "w1",
                        modality = Modality.RUNNING,
                        durationSeconds = 1_900,
                        distanceMeters = 5_100.0,
                        averageIntensity = 3.0,
                        startedAt = 1_765_150_000_000L,
                        points = 260,
                        syncStatus = SyncStatus.PENDING,
                        syncAttempts = 0
                    ),
                    Workout(
                        id = "w2",
                        modality = Modality.GYM,
                        durationSeconds = 2_400,
                        distanceMeters = 0.0,
                        averageIntensity = 2.1,
                        startedAt = 1_765_130_000_000L,
                        points = 185,
                        syncStatus = SyncStatus.FAILED,
                        syncAttempts = 3,
                        lastSyncError = "Tempo esgotado ao enviar o treino."
                    )
                )
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onAction = {},
            onNavigateBack = {}
        )
    }
}
