package com.moviclub.app.features.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.profile.components.AthleteProfileCard
import com.moviclub.app.features.profile.components.LogoutButton
import com.moviclub.app.features.profile.components.LogoutConfirmDialog
import com.moviclub.app.features.profile.components.ProfileOption
import com.moviclub.app.features.profile.components.ProfileSwitchOption
import com.moviclub.app.features.profile.components.formatPrivacySubtitle
import com.moviclub.app.features.profile.components.formatSyncSubtitle

@Composable
fun ProfileView(
    uiState: ProfileUiState,
    onAction: (ProfileAction) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item(key = "header") {
            ProfileHeader()
        }

        item(key = "athlete_card") {
            AthleteProfileCard(
                displayName = uiState.displayName,
                username = uiState.username,
                photoUrl = uiState.photoUrl,
                profileScore = uiState.profileScore,
                bestStreakDays = uiState.bestStreakDays,
                totalWorkouts = uiState.totalWorkouts,
                currentLeague = uiState.currentLeague,
                onEditClick = { onAction(ProfileAction.EditProfile) }
            )
        }

        item(key = "training_hardware_section") {
            TrainingHardwareSection(
                pendingSyncCount = uiState.pendingSyncCount,
                onAction = onAction
            )
        }

        item(key = "app_section") {
            AppSettingsSection(
                uiState = uiState,
                onAction = onAction
            )
        }

        item(key = "logout_action") {
            LogoutButton(
                onClick = { onAction(ProfileAction.RequestLogout) },
                isSigningOut = uiState.isSigningOut
            )
        }
    }

    if (uiState.showLogoutDialog) {
        LogoutConfirmDialog(
            pendingSyncCount = uiState.pendingSyncCountAtLogoutPrompt,
            onSyncBeforeLogout = { onAction(ProfileAction.SyncBeforeLogout) },
            onConfirmLogout = { onAction(ProfileAction.ConfirmLogout) },
            onDismiss = { onAction(ProfileAction.DismissLogoutDialog) },
            isSigningOut = uiState.isSigningOut
        )
    }
}

@Composable
private fun ProfileHeader(modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "SUA JORNADA",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.secondary
        )
        Text(
            text = "Perfil",
            style = MaterialTheme.typography.headlineMedium
        )
    }
}

@Composable
private fun TrainingHardwareSection(
    pendingSyncCount: Int,
    onAction: (ProfileAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val hasPending = pendingSyncCount > 0
    val syncAccentColor = if (hasPending) MoviClubTheme.colors.warning else MoviClubTheme.colors.success

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Treino & Hardware", style = MaterialTheme.typography.titleLarge)

        ProfileOption(
            title = "Metas e Preferências de Treino",
            subtitle = "Meta semanal, vibração e tela ativa",
            icon = Icons.Outlined.Flag,
            onClick = { onAction(ProfileAction.OpenWorkoutPreferences) }
        )

        ProfileOption(
            title = "Sensores e Calibração",
            subtitle = "Acelerômetro, passos e sinal GPS",
            icon = Icons.Outlined.Sensors,
            onClick = { onAction(ProfileAction.OpenSensorDiagnostics) }
        )

        ProfileOption(
            title = "Sincronização Offline",
            subtitle = formatSyncSubtitle(pendingSyncCount),
            icon = if (hasPending) Icons.Outlined.CloudUpload else Icons.Outlined.CloudDone,
            onClick = { onAction(ProfileAction.OpenSyncQueue) },
            iconTint = syncAccentColor,
            subtitleColor = syncAccentColor
        )
    }
}

@Composable
private fun AppSettingsSection(
    uiState: ProfileUiState,
    onAction: (ProfileAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Aplicativo", style = MaterialTheme.typography.titleLarge)

        ProfileSwitchOption(
            title = "Lembrete diário de streak",
            subtitle = "Notificação para manter sua ofensiva ativa",
            icon = Icons.Outlined.Notifications,
            checked = uiState.streakReminderEnabled,
            onCheckedChange = { onAction(ProfileAction.ToggleStreakReminder(it)) }
        )

        ProfileSwitchOption(
            title = "Alertas de ranking",
            subtitle = "Avisos de mudança de posição e liga",
            icon = Icons.Outlined.EmojiEvents,
            checked = uiState.rankingAlertsEnabled,
            onCheckedChange = { onAction(ProfileAction.ToggleRankingAlerts(it)) }
        )

        ProfileSwitchOption(
            title = "Visível no Ranking Global",
            subtitle = formatPrivacySubtitle(uiState.isPublicOnGlobalRanking),
            icon = Icons.Outlined.Public,
            checked = uiState.isPublicOnGlobalRanking,
            onCheckedChange = { onAction(ProfileAction.ToggleGlobalRankingPrivacy(it)) }
        )

        ProfileOption(
            title = "Ajuda e Sobre o MoviClub",
            subtitle = "Versão 1.0 • Fórmula de pontos e pesos por modalidade",
            icon = Icons.AutoMirrored.Outlined.HelpOutline,
            onClick = { onAction(ProfileAction.OpenAbout) }
        )
    }
}

@Preview(showBackground = true, heightDp = 1100)
@Composable
private fun ProfileViewSyncedPreview() {
    MoviClubTheme {
        ProfileView(
            uiState = ProfileUiState(
                displayName = "Allan Silva",
                username = "allan_movi",
                profileScore = 84,
                bestStreakDays = 14,
                totalWorkouts = 38,
                currentLeague = League.GOLD,
                pendingSyncCount = 0
            ),
            onAction = {}
        )
    }
}

@Preview(showBackground = true, heightDp = 1100)
@Composable
private fun ProfileViewPendingSyncPreview() {
    MoviClubTheme {
        ProfileView(
            uiState = ProfileUiState(
                displayName = "Allan Silva",
                username = "allan_movi",
                profileScore = 62,
                bestStreakDays = 7,
                totalWorkouts = 12,
                currentLeague = League.SILVER,
                pendingSyncCount = 2
            ),
            onAction = {}
        )
    }
}
