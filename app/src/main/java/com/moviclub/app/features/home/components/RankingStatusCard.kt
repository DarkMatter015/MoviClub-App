package com.moviclub.app.features.home.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.home.RankingSnapshotUi

@Composable
fun RankingStatusCard(
    ranking: RankingSnapshotUi,
    isOffline: Boolean,
    cachedAtLabel: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val position = ranking.position
    val title = when {
        position != null -> "Sua posição no mês"
        ranking.currentMonthPoints > 0 -> "${ranking.currentMonthPoints} pts neste mês"
        else -> "A temporada está aberta"
    }
    val motivationalText = when {
        position == 1 -> "Você está liderando sua liga neste mês!"
        position != null && ranking.pointsToNextPosition != null ->
            "Faltam ${ranking.pointsToNextPosition} pts para alcançar o #${position - 1}"
        ranking.currentMonthPoints > 0 -> "Continue somando pontos para subir de liga."
        else -> "Registre seu primeiro treino para entrar no ranking."
    }
    val rightValue = when {
        position != null -> "#$position"
        ranking.currentMonthPoints > 0 -> "${ranking.currentMonthPoints}"
        else -> "—"
    }

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        text = "LIGA ${ranking.league.displayName.uppercase()}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MoviClubTheme.colors.warning,
                        fontWeight = FontWeight.Bold
                    )
                    Text(text = title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = motivationalText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = rightValue,
                    style = MoviClubTheme.telemetry.large,
                    color = if (position != null || ranking.currentMonthPoints > 0) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            if (isOffline) {
                OfflineCacheTag(updatedAt = cachedAtLabel)
            }
        }
    }
}

@Composable
internal fun OfflineCacheTag(
    updatedAt: String?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.WifiOff,
            contentDescription = null,
            tint = MoviClubTheme.colors.warning,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = formatOfflineCacheLabel(updatedAt),
            style = MaterialTheme.typography.labelSmall,
            color = MoviClubTheme.colors.warning
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun RankingStatusCardPreview() {
    MoviClubTheme {
        RankingStatusCard(
            ranking = RankingSnapshotUi(
                league = League.SILVER,
                currentMonthPoints = 620,
                position = 4,
                pointsToNextPosition = 85
            ),
            isOffline = true,
            cachedAtLabel = "14:20",
            onClick = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}