package com.moviclub.app.features.profile.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.theme.MoviClubTheme

@Composable
fun AthleteProfileCard(
    displayName: String,
    username: String,
    profileScore: Int,
    bestStreakDays: Int,
    totalWorkouts: Int,
    currentLeague: League,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val mutedOnPrimary = onPrimary.copy(alpha = 0.72f)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Avatar/iniciais + Nome + @username + Ícone de edição (edit_profile)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .background(MaterialTheme.colorScheme.secondary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = formatInitials(displayName),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondary,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = onPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "@$username",
                        style = MaterialTheme.typography.bodyMedium,
                        color = mutedOnPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onEditClick,
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = onPrimary.copy(alpha = 0.12f),
                        contentColor = onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Editar perfil"
                    )
                }
            }

            // Nota do Perfil (0 a 100) + legenda oficial dos últimos 30 dias
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ProfileScoreGauge(
                    score = profileScore,
                    trackColor = onPrimary.copy(alpha = 0.16f),
                    progressColor = MaterialTheme.colorScheme.secondary,
                    valueColor = onPrimary,
                    labelColor = mutedOnPrimary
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
                        text = "Baseada na sua constância e intensidade nos últimos 30 dias",
                        style = MaterialTheme.typography.bodySmall,
                        color = mutedOnPrimary
                    )
                }
            }

            HorizontalDivider(color = onPrimary.copy(alpha = 0.12f))

            // 3 indicadores rápidos: Melhor Streak, Total de Treinos e Liga Atual
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickMetricItem(
                    label = "Melhor Streak",
                    value = formatStreak(bestStreakDays),
                    valueColor = onPrimary,
                    labelColor = mutedOnPrimary,
                    useTelemetry = true,
                    modifier = Modifier.weight(1f)
                )
                QuickMetricItem(
                    label = "Total de Treinos",
                    value = totalWorkouts.toString(),
                    valueColor = onPrimary,
                    labelColor = mutedOnPrimary,
                    useTelemetry = true,
                    modifier = Modifier.weight(1f)
                )
                QuickMetricItem(
                    label = "Liga Atual",
                    value = currentLeague.displayName,
                    valueColor = MoviClubTheme.colors.warning,
                    labelColor = mutedOnPrimary,
                    useTelemetry = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun QuickMetricItem(
    label: String,
    value: String,
    valueColor: Color,
    labelColor: Color,
    useTelemetry: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = value,
            style = if (useTelemetry) MoviClubTheme.telemetry.medium else MaterialTheme.typography.titleMedium,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AthleteProfileCardPreview() {
    MoviClubTheme {
        AthleteProfileCard(
            displayName = "Allan Silva",
            username = "allan_movi",
            profileScore = 84,
            bestStreakDays = 14,
            totalWorkouts = 38,
            currentLeague = League.GOLD,
            onEditClick = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}