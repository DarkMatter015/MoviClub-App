package com.moviclub.app.features.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.designsystem.components.UserAvatar
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.profile.components.ProfileOption

@Composable
fun ProfileView(
    uiState: ProfileUiState,
    onAction: (ProfileAction) -> Unit,
    modifier: Modifier = Modifier
) {
    if (uiState.showSignOutDialog) {
        val pendingCount = uiState.pendingSyncCountAtSignOutPrompt
        AlertDialog(
            onDismissRequest = { onAction(ProfileAction.DismissSignOutDialog) },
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
                Text(
                    text = if (pendingCount > 0) {
                        "Você tem $pendingCount treino(s) não sincronizado(s). " +
                            "Sair agora descartará esses dados locais. Deseja sair mesmo assim?"
                    } else {
                        "Seus dados locais de cache serão limpos neste aparelho e você precisará entrar novamente com sua conta Google."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { onAction(ProfileAction.ConfirmSignOut) },
                    enabled = !uiState.isSigningOut
                ) {
                    Text(
                        text = if (uiState.isSigningOut) "Saindo..." else "Sair da Conta",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { onAction(ProfileAction.DismissSignOutDialog) },
                    enabled = !uiState.isSigningOut
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "SUA JORNADA",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.secondary
            )
            Text("Perfil", style = MaterialTheme.typography.headlineMedium)
        }

        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    UserAvatar(
                        displayName = uiState.displayName,
                        photoUrl = uiState.photoUrl,
                        size = 56.dp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = uiState.displayName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Text(
                            text = if (uiState.username.isNotBlank()) {
                                "@${uiState.username}"
                            } else {
                                "@seu_usuario"
                            },
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f)
                        )
                    }
                }

                Text(
                    text = "NOTA DO PERFIL",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (uiState.totalWorkouts == 0) "—" else "${uiState.profileScore}",
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "/ 100",
                        modifier = Modifier.padding(bottom = 8.dp),
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
                    )
                }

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

                Text(
                    text = "Constância e intensidade nos últimos 30 dias.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Treino e hardware", style = MaterialTheme.typography.titleLarge)
            val syncSubtitle = if (uiState.pendingSyncCount == 0) {
                "Tudo sincronizado"
            } else {
                "${uiState.pendingSyncCount} treino(s) na fila"
            }
            listOf(
                "Metas e preferências" to "Ajuste sua rotina semanal",
                "Sensores e calibração" to "Confira os sensores do aparelho",
                "Sincronização offline" to syncSubtitle
            ).forEach { (title, subtitle) -> ProfileOption(title, subtitle) }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Aplicativo", style = MaterialTheme.typography.titleLarge)
            listOf(
                "Notificações" to "Lembretes e novidades",
                "Privacidade" to "Controle a visibilidade do perfil",
                "Ajuda e sobre" to "Pontuação, ligas e MoviClub"
            ).forEach { (title, subtitle) -> ProfileOption(title, subtitle) }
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
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.65f)
        )
        Text(
            text = value,
            style = MoviClubTheme.telemetry.medium,
            color = MaterialTheme.colorScheme.onPrimary
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ProfileViewPreview() {
    MoviClubTheme {
        ProfileView(
            uiState = ProfileUiState(
                displayName = "Lucas Silva",
                username = "lucas_run",
                profileScore = 82,
                totalWorkouts = 14,
                bestStreak = 6,
                currentLeague = League.SILVER,
                pendingSyncCount = 0
            ),
            onAction = {}
        )
    }
}
