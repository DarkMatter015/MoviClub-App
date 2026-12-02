package com.moviclub.app.features.workout

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.GymExercise
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.theme.DeepGraphite
import com.moviclub.app.core.tracking.TrackingState
import com.moviclub.app.features.workout.components.GymExercises
import com.moviclub.app.features.workout.components.WorkoutMetric

@Composable
fun WorkoutActiveView(
    modality: Modality,
    state: TrackingState,
    onExercisesChange: (List<GymExercise>) -> Unit = {},
    isPaused: Boolean,
    onTogglePause: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize().background(DeepGraphite).padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("SESSÃO EM ANDAMENTO", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    modality.displayName.uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "PESO  ${modality.multiplier}×",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }

        Column(
            modifier = if (modality.usesLocation) Modifier
            else Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {

            Text(
                text = state.timeText, /* ... */
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = FontFamily.Monospace,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onPrimary,
                textAlign = TextAlign.Center
            )
            if (modality.usesLocation) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    WorkoutMetric(value = state.distanceText, label = "KM")
                    WorkoutMetric(value = "${state.steps}", label = "PASSOS")
                    WorkoutMetric(value = "${state.points}", label = "PONTOS")
                }
            } else {
                WorkoutMetric(value = "${state.points}", label = "PONTOS")
                GymExercises(state.exercises, onExercisesChange)
            }
//            Text(
//                "As métricas ao vivo serão exibidas aqui durante o treino.",
//                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.68f),
//                textAlign = TextAlign.Center,
//                style = MaterialTheme.typography.bodyMedium
//            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onTogglePause,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                )
            ) {
                Text(if (state.paused) "RETOMAR" else "PAUSAR", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onFinish,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = CircleShape,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onPrimary)
            ) {
                Text("FINALIZAR TREINO")
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun WorkoutActiveViewPreview() {
    WorkoutActiveView(
        modality = Modality.RUNNING,
        isPaused = false,
        onTogglePause = {},
        onFinish = {},
        state = TrackingState()
    )
}
