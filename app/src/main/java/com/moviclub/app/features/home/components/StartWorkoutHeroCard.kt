package com.moviclub.app.features.home.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.home.HomeUiState

@Composable
fun StartWorkoutHeroCard(
    headline: String,
    subtitle: String,
    onStartWorkoutClick: () -> Unit,
    onQuickSelectModality: (Modality) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.80f)
                )
            }

            Button(
                onClick = onStartWorkoutClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                )
            ) {
                Text("INICIAR TREINO", fontWeight = FontWeight.Bold)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Modality.entries.forEach { modality ->
                    OutlinedButton(
                        onClick = { onQuickSelectModality(modality) },
                        modifier = Modifier.weight(1f),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.35f)
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text(
                            text = modality.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Seleciona título e subtítulo contextuais do card herói priorizando, nesta ordem:
 * meta concluída hoje, treino já feito no dia, último treino restante da meta, manutenção da ofensiva
 * e incentivo inicial.
 */
fun buildHomeHeroCopy(state: HomeUiState): Pair<String, String> {
    val remaining = (state.weeklyGoalTarget - state.weeklyCurrentProgress).coerceAtLeast(0)
    val remainingTargetText = when {
        remaining <= 0 -> null
        state.weeklyGoalType == WeeklyGoalType.WORKOUTS_COUNT -> {
            if (remaining == 1) "falta 1 treino" else "faltam $remaining treinos"
        }
        else -> "faltam $remaining pts"
    }
    val rankGap = state.ranking.let { r ->
        val pos = r.position
        val gap = r.pointsToNextPosition
        if (pos != null && pos > 1 && gap != null && gap > 0) {
            "$gap pts para #${pos - 1}"
        } else {
            null
        }
    }

    return when {
        state.isWeeklyGoalCompleted && state.trainedToday -> {
            val detail = rankGap ?: "${state.ranking.currentMonthPoints} pts na Liga ${state.ranking.league.displayName}"
            "META SEMANAL CONCLUÍDA" to "+${state.pointsToday} pts hoje • ${state.activeMinutesToday} min ativos • $detail"
        }

        state.trainedToday -> {
            val goalSuffix = remainingTargetText?.let { " • ${it.replaceFirstChar(Char::uppercase)} para +100 pts" }
                ?: " • ${state.ranking.currentMonthPoints} pts no mês"
            "TREINO DE HOJE FEITO" to "+${state.pointsToday} pts hoje • ${state.activeMinutesToday} min ativos$goalSuffix"
        }

        state.weeklyGoalType == WeeklyGoalType.WORKOUTS_COUNT && remaining == 1 && !state.isWeeklyGoalCompleted -> {
            val streakPart = if (state.effectiveStreak > 0) " • Ofensiva ${state.effectiveStreak}d" else ""
            "FALTA 1 TREINO PARA A META" to "Conclua hoje para garantir +100 pts de bônus$streakPart."
        }

        state.effectiveStreak > 0 -> {
            val nextPart = rankGap ?: remainingTargetText?.replaceFirstChar(Char::uppercase)
                ?: "${state.weeklyCurrentProgress}/${state.weeklyGoalTarget} na semana"
            "MANTENHA SUA OFENSIVA DE ${state.effectiveStreak}D" to "Treine hoje para não zerar a sequência • $nextPart"
        }

        state.weeklyCurrentProgress > 0 && state.weeklyGoalTarget > 0 -> {
            val nextPart = remainingTargetText ?: rankGap ?: "mantenha a consistência"
            "SEMANA EM RITMO (${state.weeklyCurrentProgress}/${state.weeklyGoalTarget})" to "Você já pontuou esta semana • $nextPart para +100 pts."
        }

        else -> {
            val goalSummary = when (state.weeklyGoalType) {
                WeeklyGoalType.WORKOUTS_COUNT -> "${state.weeklyGoalTarget} treinos na semana valem +100 pts extras."
                WeeklyGoalType.POINTS -> "Meta de ${state.weeklyGoalTarget} pts semanais vale +100 pts extras."
            }
            "PRONTO PARA COMEÇAR" to goalSummary
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun StartWorkoutHeroCardPreview() {
    MoviClubTheme {
        StartWorkoutHeroCard(
            headline = "MANTENHA SUA OFENSIVA DE 6D",
            subtitle = "Treine hoje para não zerar a sequência • 85 pts para #3",
            onStartWorkoutClick = {},
            onQuickSelectModality = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
