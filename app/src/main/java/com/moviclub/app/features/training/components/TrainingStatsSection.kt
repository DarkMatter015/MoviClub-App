package com.moviclub.app.features.training.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.training.StatsPeriod
import com.moviclub.app.features.training.TrainingStats

/** Seletor de período (Semana/Mês/Total) acompanhado dos cards de totalizadores do usuário. */
@Composable
fun TrainingStatsSection(
    period: StatsPeriod,
    stats: TrainingStats,
    onSelectPeriod: (StatsPeriod) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            StatsPeriod.entries.forEachIndexed { index, option ->
                SegmentedButton(
                    selected = option == period,
                    onClick = { onSelectPeriod(option) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = StatsPeriod.entries.size),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primary,
                        activeContentColor = MaterialTheme.colorScheme.onPrimary,
                        activeBorderColor = MaterialTheme.colorScheme.primary,
                        inactiveBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    icon = {}
                ) {
                    Text(option.label)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(label = "Treinos", value = stats.workouts.toString(), modifier = Modifier.weight(1f))
            StatCard(label = "Pontos", value = stats.points.toString(), modifier = Modifier.weight(1f))
            StatCard(label = "Min. ativos", value = stats.activeMinutes.toString(), modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(value, style = MoviClubTheme.telemetry.large, maxLines = 1)
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun TrainingStatsSectionPreview() {
    MoviClubTheme {
        TrainingStatsSection(
            period = StatsPeriod.WEEK,
            stats = TrainingStats(workouts = 4, points = 612, activeMinutes = 185),
            onSelectPeriod = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
