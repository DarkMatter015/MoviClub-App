package com.moviclub.app.features.profile.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.theme.MoviClubTheme

@Composable
fun ProfileScoreGauge(
    score: Int,
    trackColor: Color,
    progressColor: Color,
    valueColor: Color,
    labelColor: Color,
    modifier: Modifier = Modifier
) {
    val clampedScore = score.coerceIn(0, 100)
    val sweepAngle = (clampedScore / 100f) * 360f

    Box(
        modifier = modifier
            .size(88.dp)
            .semantics { contentDescription = "Nota do perfil: $clampedScore de 100" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(88.dp)) {
            val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke
            )
            if (clampedScore > 0) {
                drawArc(
                    color = progressColor,
                    startAngle = -90f,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    style = stroke
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = clampedScore.toString(),
                style = MoviClubTheme.telemetry.large,
                color = valueColor
            )
            Text(
                text = "/ 100",
                style = MoviClubTheme.telemetry.small,
                color = labelColor
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ProfileScoreGaugePreview() {
    MoviClubTheme {
        Surface(color = MaterialTheme.colorScheme.primary) {
            ProfileScoreGauge(
                score = 84,
                trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                progressColor = MaterialTheme.colorScheme.secondary,
                valueColor = MaterialTheme.colorScheme.onPrimary,
                labelColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f),
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}