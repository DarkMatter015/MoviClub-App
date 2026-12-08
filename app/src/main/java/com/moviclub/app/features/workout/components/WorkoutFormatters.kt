package com.moviclub.app.features.workout.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.theme.MoviClubTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val PtBr: Locale = Locale.forLanguageTag("pt-BR")
private val FullDateTimeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm", PtBr)
private val ShortDateTimeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM HH:mm", PtBr)

internal fun formatChronometer(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val h = safe / 3600L
    val m = (safe % 3600L) / 60L
    val s = safe % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}

internal fun formatHumanDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val h = safe / 3600L
    val m = (safe % 3600L) / 60L
    val s = safe % 60L
    return when {
        h > 0 -> String.format(PtBr, "%dh %02dmin", h, m)
        m > 0 -> String.format(PtBr, "%dmin %02ds", m, s)
        else -> "${s}s"
    }
}

internal fun formatDistanceKm(distanceMeters: Double): String =
    String.format(PtBr, "%.2f", distanceMeters.coerceAtLeast(0.0) / 1000.0)

internal fun formatPaceMinPerKm(paceSecPerKm: Int?): String {
    if (paceSecPerKm == null || paceSecPerKm <= 0) return "—:—"
    val min = paceSecPerKm / 60
    val sec = paceSecPerKm % 60
    return String.format(Locale.US, "%d:%02d", min, sec)
}

internal fun computePaceSecPerKm(activeDurationSec: Long, distanceMeters: Double): Int? {
    if (activeDurationSec <= 0L || distanceMeters < 50.0) return null
    val km = distanceMeters / 1000.0
    return (activeDurationSec / km).toInt().coerceIn(60, 3600)
}

internal fun formatVolumeKg(volumeKg: Double): String =
    if (volumeKg >= 1000.0) {
        String.format(PtBr, "%,.0f", volumeKg)
    } else if (volumeKg % 1.0 == 0.0) {
        volumeKg.toInt().toString()
    } else {
        String.format(PtBr, "%.1f", volumeKg)
    }

internal fun formatCompactWeight(weightKg: Double): String =
    if (weightKg % 1.0 == 0.0) {
        weightKg.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", weightKg)
    }

internal fun formatMultiplier(modality: Modality): String =
    String.format(Locale.US, "%.1f×", modality.multiplier)

internal fun formatFullDateTime(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
    FullDateTimeFormat.format(Instant.ofEpochMilli(epochMillis).atZone(zoneId))

internal fun formatShortDateTime(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
    ShortDateTimeFormat.format(Instant.ofEpochMilli(epochMillis).atZone(zoneId))

@Composable
fun IntensityChartCard(
    samples: List<Float>,
    averageIntensity: Double,
    maxIntensity: Float,
    modifier: Modifier = Modifier,
    title: String = "Curva de Intensidade (5s)"
) {
    val lineColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outline

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = String.format(PtBr, "Méd %.1f • Máx %.1f m/s²", averageIntensity, maxIntensity),
                    style = MoviClubTheme.telemetry.small,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (samples.isEmpty()) {
                Text(
                    text = "Sem amostras de intensidade registradas nesta sessão.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                ) {
                    val width = size.width
                    val height = size.height
                    val maxVal = (samples.maxOrNull() ?: 1f).coerceAtLeast(2f)

                    // Minimal horizontal reference grid lines
                    for (step in 1..3) {
                        val y = height * (step / 4f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(width, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }

                    if (samples.size == 1) {
                        val y = height * (1f - (samples.first() / maxVal).coerceIn(0f, 1f))
                        drawCircle(
                            color = lineColor,
                            radius = 5.dp.toPx(),
                            center = Offset(width / 2f, y)
                        )
                        return@Canvas
                    }

                    val linePath = Path()
                    val fillPath = Path()
                    val stepX = width / (samples.size - 1).coerceAtLeast(1)

                    samples.forEachIndexed { index, value ->
                        val x = index * stepX
                        val normalized = (value / maxVal).coerceIn(0f, 1f)
                        val y = height - (normalized * (height - 12.dp.toPx())) - 6.dp.toPx()
                        if (index == 0) {
                            linePath.moveTo(x, y)
                            fillPath.moveTo(x, height)
                            fillPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                    }

                    fillPath.lineTo(width, height)
                    fillPath.close()

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                lineColor.copy(alpha = 0.25f),
                                lineColor.copy(alpha = 0.02f)
                            )
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = lineColor,
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun IntensityChartCardPreview() {
    MoviClubTheme {
        IntensityChartCard(
            samples = listOf(1.2f, 2.4f, 3.8f, 3.2f, 4.5f, 5.1f, 3.9f, 2.7f, 4.2f, 3.0f),
            averageIntensity = 3.4,
            maxIntensity = 5.1f,
            modifier = Modifier.padding(16.dp)
        )
    }
}
