package com.moviclub.app.features.home.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.home.WeekDayStatus

@Composable
fun WeeklyProgressCard(
    pointsToday: Int,
    activeMinutesToday: Long,
    goalType: WeeklyGoalType,
    weeklyCompleted: Int,
    weeklyTarget: Int,
    weeklyProgress: Float,
    isGoalCompleted: Boolean,
    weekDays: List<WeekDayStatus>,
    modifier: Modifier = Modifier
) {
    val progressLabel = when (goalType) {
        WeeklyGoalType.WORKOUTS_COUNT -> "$weeklyCompleted de $weeklyTarget treinos"
        WeeklyGoalType.POINTS -> "$weeklyCompleted de $weeklyTarget pts"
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
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TodayMetric(
                    label = "Pontos hoje",
                    value = "+$pointsToday pts",
                    highlight = pointsToday > 0,
                    modifier = Modifier.weight(1f)
                )
                TodayMetric(
                    label = "Tempo ativo hoje",
                    value = "$activeMinutesToday min",
                    highlight = false,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(progressLabel, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (isGoalCompleted) {
                            "Meta concluída! +${GameRules.WEEKLY_GOAL_BONUS_POINTS} pts"
                        } else {
                            "+${GameRules.WEEKLY_GOAL_BONUS_POINTS} pts de bônus"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isGoalCompleted) {
                            MoviClubTheme.colors.success
                        } else {
                            MaterialTheme.colorScheme.secondary
                        }
                    )
                }

                LinearProgressIndicator(
                    progress = { weeklyProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp),
                    color = if (isGoalCompleted) {
                        MoviClubTheme.colors.success
                    } else {
                        MaterialTheme.colorScheme.secondary
                    },
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round,
                    gapSize = 0.dp,
                    drawStopIndicator = {}
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                weekDays.forEach { day ->
                    WeekDayCircle(day = day)
                }
            }
        }
    }
}

@Composable
private fun TodayMetric(
    label: String,
    value: String,
    highlight: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = value,
            style = MoviClubTheme.telemetry.large,
            color = if (highlight) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun WeekDayCircle(
    day: WeekDayStatus,
    modifier: Modifier = Modifier
) {
    val activeColor = MaterialTheme.colorScheme.secondary
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val outlineColor = MaterialTheme.colorScheme.outline
    val textColor = when {
        day.hasWorkout -> MaterialTheme.colorScheme.onSecondary
        day.isToday -> activeColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = modifier.size(34.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(34.dp)) {
            when {
                day.hasWorkout -> drawCircle(color = activeColor)
                day.isToday -> drawCircle(
                    color = activeColor,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    )
                )
                else -> {
                    drawCircle(color = surfaceVariant)
                    drawCircle(color = outlineColor, style = Stroke(width = 1.dp.toPx()))
                }
            }
        }
        Text(
            text = day.shortLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (day.hasWorkout || day.isToday) FontWeight.Bold else FontWeight.Medium,
            color = textColor
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun WeeklyProgressCardPreview() {
    MoviClubTheme {
        WeeklyProgressCard(
            pointsToday = 145,
            activeMinutesToday = 42,
            goalType = WeeklyGoalType.WORKOUTS_COUNT,
            weeklyCompleted = 2,
            weeklyTarget = 4,
            weeklyProgress = 0.5f,
            isGoalCompleted = false,
            weekDays = listOf(
                WeekDayStatus("S", hasWorkout = true, isToday = false),
                WeekDayStatus("T", hasWorkout = false, isToday = false),
                WeekDayStatus("Q", hasWorkout = true, isToday = false),
                WeekDayStatus("Q", hasWorkout = false, isToday = true),
                WeekDayStatus("S", hasWorkout = false, isToday = false),
                WeekDayStatus("S", hasWorkout = false, isToday = false),
                WeekDayStatus("D", hasWorkout = false, isToday = false)
            ),
            modifier = Modifier.padding(16.dp)
        )
    }
}