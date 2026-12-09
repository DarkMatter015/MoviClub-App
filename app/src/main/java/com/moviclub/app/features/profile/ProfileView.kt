package com.moviclub.app.features.profile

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.designsystem.components.UserAvatar
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.ThemeMode
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.profile.components.DailyReminderNotificationGroup
import com.moviclub.app.features.profile.components.ProfileOption
import com.moviclub.app.features.profile.components.ProfileScoreGauge
import com.moviclub.app.features.profile.components.ProfileSwitchRow

@Composable
fun ProfileView(
    uiState: ProfileUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (ProfileAction) -> Unit,
    modifier: Modifier = Modifier,
    showLiveUpdatesOption: Boolean = false,
    isLiveUpdatesEnabled: Boolean = false,
    onOpenLiveUpdatesSettings: () -> Unit = {}
) {
    if (uiState.showSignOutDialog) {
        SignOutConfirmationDialog(
            pendingCount = uiState.pendingSyncCountAtSignOutPrompt,
            isSigningOut = uiState.isSigningOut,
            onSyncBeforeSignOut = { onAction(ProfileAction.SyncBeforeSignOutClicked) },
            onConfirmSignOut = { onAction(ProfileAction.ConfirmSignOut) },
            onDismiss = { onAction(ProfileAction.DismissSignOutDialog) }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "SUA JORNADA",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Perfil",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            AthleteHeroCard(
                uiState = uiState,
                onEditProfileClick = { onAction(ProfileAction.EditProfileClicked) }
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Treino e hardware",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                val syncSubtitle = if (uiState.pendingSyncCount == 0) {
                    "Tudo sincronizado"
                } else {
                    "${uiState.pendingSyncCount} treino(s) na fila"
                }

                ProfileOption(
                    title = "Metas e preferências",
                    subtitle = "Meta semanal, vibração e tela ativa",
                    leadingIcon = Icons.Outlined.Flag,
                    onClick = { onAction(ProfileAction.WorkoutPreferencesClicked) }
                )
                ProfileOption(
                    title = "Sensores e calibração",
                    subtitle = "Acelerômetro, passos e GPS ao vivo",
                    leadingIcon = Icons.Outlined.Sensors,
                    onClick = { onAction(ProfileAction.SensorDiagnosticsClicked) }
                )
                ProfileOption(
                    title = "Sincronização offline",
                    subtitle = syncSubtitle,
                    leadingIcon = if (uiState.pendingSyncCount == 0) {
                        Icons.Outlined.CloudDone
                    } else {
                        Icons.Outlined.CloudUpload
                    },
                    badgeText = if (uiState.pendingSyncCount > 0) {
                        "${uiState.pendingSyncCount}"
                    } else {
                        null
                    },
                    isWarningBadge = uiState.pendingSyncCount > 0,
                    onClick = { onAction(ProfileAction.SyncQueueClicked) }
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Aplicativo",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                AppearanceCard(
                    selectedMode = uiState.themeMode,
                    onSelectMode = { mode -> onAction(ProfileAction.SelectThemeMode(mode)) }
                )

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "NOTIFICAÇÕES LOCAIS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp)
                        )

                        DailyReminderNotificationGroup(
                            enabled = uiState.notifyStreakReminder,
                            hour = uiState.streakReminderHour,
                            minute = uiState.streakReminderMinute,
                            formattedTime = uiState.formattedReminderTime,
                            isExpanded = uiState.isReminderTimeExpanded,
                            onToggleEnabled = { enabled ->
                                onAction(ProfileAction.ToggleStreakReminder(enabled))
                            },
                            onToggleExpanded = {
                                onAction(ProfileAction.ReminderTimeClicked)
                            },
                            onCollapse = {
                                onAction(ProfileAction.CollapseReminderTimePicker)
                            },
                            onConfirmTime = { hour, minute ->
                                onAction(ProfileAction.ConfirmReminderTime(hour, minute))
                            }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outline
                        )

                        ProfileSwitchRow(
                            title = "Avisos locais de liga e ranking",
                            subtitle = "Subida de liga, bônus semanal e fim de mês",
                            leadingIcon = Icons.Outlined.EmojiEvents,
                            checked = uiState.notifyRankingAlerts,
                            onCheckedChange = { enabled ->
                                onAction(ProfileAction.ToggleRankingAlerts(enabled))
                            }
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outline
                        )

                        ProfileSwitchRow(
                            title = "Notificações sociais",
                            subtitle = "Chats recebidos, reações no feed e pedidos de amizade",
                            leadingIcon = Icons.Outlined.NotificationsActive,
                            checked = uiState.notifySocialAlerts,
                            onCheckedChange = { enabled ->
                                onAction(ProfileAction.ToggleSocialAlerts(enabled))
                            }
                        )

                        if (showLiveUpdatesOption) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                color = MaterialTheme.colorScheme.outline
                            )
                            ProfileOption(
                                title = "Notificações ao vivo (Now Bar)",
                                subtitle = if (isLiveUpdatesEnabled) {
                                    "Ativo na barra de status e tela de bloqueio"
                                } else {
                                    "Toque para permitir cronômetro na Now Bar"
                                },
                                leadingIcon = Icons.Outlined.NotificationsActive,
                                onClick = onOpenLiveUpdatesSettings
                            )
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "PRIVACIDADE",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp)
                        )
                        ProfileSwitchRow(
                            title = "Exibir meu perfil no Ranking Global",
                            subtitle = if (!uiState.isOnline) {
                                "Offline — conecte-se à internet para alterar na nuvem"
                            } else if (uiState.isPublicOnGlobalRanking) {
                                "Seu perfil aparece na classificação geral do mês"
                            } else {
                                "Oculto do Ranking Global (visível para amigos e grupos)"
                            },
                            leadingIcon = Icons.Outlined.Public,
                            checked = uiState.isPublicOnGlobalRanking,
                            enabled = !uiState.isUpdatingPrivacy,
                            isLoading = uiState.isUpdatingPrivacy,
                            onCheckedChange = { isPublic ->
                                onAction(ProfileAction.ToggleGlobalRankingVisibility(isPublic))
                            }
                        )
                    }
                }

                ProfileOption(
                    title = "Ajuda e sobre o MoviClub",
                    subtitle = "Pontuação, pesos, ligas, XP e versão do app",
                    leadingIcon = Icons.Outlined.Info,
                    onClick = { onAction(ProfileAction.AboutClicked) }
                )
            }

            OutlinedButton(
                onClick = { onAction(ProfileAction.SignOutClicked) },
                enabled = !uiState.isSigningOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = CircleShape,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                if (uiState.isSigningOut) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Text(
                        text = "Sair da Conta",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun AppearanceCard(
    selectedMode: ThemeMode,
    onSelectMode: (ThemeMode) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "APARÊNCIA",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Tema do aplicativo",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Escolha entre tema do sistema, claro ou escuro",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    val isSelected = mode == selectedMode
                    Surface(
                        onClick = { onSelectMode(mode) },
                        modifier = Modifier
                            .weight(1f)
                            .semantics { selected = isSelected },
                        shape = CircleShape,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.outline
                            }
                        )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AthleteHeroCard(
    uiState: ProfileUiState,
    onEditProfileClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                UserAvatar(
                    displayName = uiState.displayName,
                    photoUrl = uiState.photoUrl,
                    size = 58.dp
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = uiState.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (uiState.username.isNotBlank()) {
                            "@${uiState.username}"
                        } else {
                            "@seu_usuario"
                        },
                        style = MoviClubTheme.telemetry.small,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedIconButton(
                    onClick = onEditProfileClick,
                    modifier = Modifier.size(42.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Editar perfil",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                ProfileScoreGauge(
                    score = uiState.profileScore,
                    hasWorkouts = uiState.totalWorkouts > 0
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "NOTA DO PERFIL",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (uiState.totalWorkouts == 0) {
                            "Comece a pontuar"
                        } else {
                            "Reputação contínua"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Constância e intensidade nos últimos 30 dias.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ProfileStatItem(
                    label = "MELHOR STREAK",
                    value = "${uiState.bestStreak}d"
                )
                ProfileStatItem(
                    label = "TREINOS",
                    value = "${uiState.totalWorkouts}"
                )
                ProfileStatItem(
                    label = "LIGA ATUAL",
                    value = uiState.currentLeague.displayName
                )
            }
        }
    }
}

@Composable
private fun ProfileStatItem(
    label: String,
    value: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MoviClubTheme.telemetry.medium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun SignOutConfirmationDialog(
    pendingCount: Int,
    isSigningOut: Boolean,
    onSyncBeforeSignOut: () -> Unit,
    onConfirmSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = {
            Text(
                text = if (pendingCount > 0) {
                    "Treinos não sincronizados"
                } else {
                    "Sair da conta?"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (pendingCount > 0) {
                        "Você tem $pendingCount treino(s) não sincronizado(s). " +
                            "Sair agora descartará esses dados locais. Deseja sincronizar antes?"
                    } else {
                        "Seus dados locais de cache serão limpos neste aparelho e você precisará entrar novamente com sua conta Google."
                    }
                )
                if (pendingCount > 0) {
                    Button(
                        onClick = onSyncBeforeSignOut,
                        enabled = !isSigningOut,
                        modifier = Modifier.fillMaxWidth(),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        )
                    ) {
                        Text(
                            text = "Sincronizar antes",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirmSignOut,
                enabled = !isSigningOut
            ) {
                Text(
                    text = if (isSigningOut) {
                        "Saindo..."
                    } else if (pendingCount > 0) {
                        "Sair mesmo assim"
                    } else {
                        "Sair da Conta"
                    },
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSigningOut
            ) {
                Text("Cancelar")
            }
        }
    )
}

@Preview(showBackground = true, heightDp = 1200)
@Composable
private fun ProfileViewPreview() {
    MoviClubTheme {
        ProfileView(
            uiState = ProfileUiState(
                displayName = "Lucas Silva",
                username = "lucas_run",
                profileScore = 84,
                totalWorkouts = 14,
                bestStreak = 6,
                currentLeague = League.SILVER,
                pendingSyncCount = 2,
                notifyStreakReminder = true,
                streakReminderHour = 19,
                streakReminderMinute = 0,
                isReminderTimeExpanded = true,
                notifyRankingAlerts = true,
                notifySocialAlerts = true,
                themeMode = ThemeMode.SYSTEM,
                isPublicOnGlobalRanking = true,
                isOnline = true
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onAction = {}
        )
    }
}

@Preview(showBackground = true, heightDp = 1280)
@Composable
private fun ProfileViewDarkPreview() {
    MoviClubTheme(darkTheme = true) {
        ProfileView(
            uiState = ProfileUiState(
                displayName = "Lucas Silva",
                username = "lucas_run",
                profileScore = 84,
                totalWorkouts = 14,
                bestStreak = 6,
                currentLeague = League.SILVER,
                pendingSyncCount = 2,
                notifyStreakReminder = true,
                streakReminderHour = 19,
                streakReminderMinute = 0,
                isReminderTimeExpanded = false,
                notifyRankingAlerts = true,
                notifySocialAlerts = true,
                themeMode = ThemeMode.DARK,
                isPublicOnGlobalRanking = true,
                isOnline = true
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onAction = {}
        )
    }
}
