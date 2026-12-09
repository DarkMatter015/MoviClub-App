package com.moviclub.app.features.workout.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.CompletedGymExercise
import com.moviclub.app.core.domain.model.GymSetEntry
import com.moviclub.app.core.domain.model.formatExerciseTag
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.workout.routine.ExerciseThumbnail

/** Lista de exercícios executados exibida no resumo e detalhe de treinos de academia. */
@Composable
fun CompletedGymExercisesSection(
    exercises: List<CompletedGymExercise>,
    modifier: Modifier = Modifier
) {
    if (exercises.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Exercícios registrados (${exercises.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        exercises.forEach { exercise ->
            CompletedGymExerciseCard(exercise = exercise)
        }
    }
}

@Composable
private fun CompletedGymExerciseCard(
    exercise: CompletedGymExercise,
    modifier: Modifier = Modifier
) {
    // Exibe apenas séries concluídas; se o usuário não marcou nenhuma, mostra todas para não perder o registro.
    val completedSets = exercise.sets.filter { it.isCompleted }
    val displaySets = completedSets.ifEmpty { exercise.sets }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ExerciseThumbnail(
                    imageUrl = exercise.imageUrl,
                    contentDescription = exercise.name,
                    modifier = Modifier.size(40.dp)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatExerciseTag(exercise.primaryMuscle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    color = MoviClubTheme.colors.successContainer,
                    shape = CircleShape
                ) {
                    Text(
                        text = "${formatVolumeKg(exercise.totalVolumeKg)} kg",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MoviClubTheme.telemetry.small,
                        color = MoviClubTheme.colors.success
                    )
                }
            }

            if (displaySets.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    displaySets.forEach { set ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Série ${set.setNumber}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${formatCompactWeight(set.weightKg)} kg × ${set.reps} reps",
                                style = MoviClubTheme.telemetry.medium,
                                color = if (set.isCompleted) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CompletedGymExercisesSectionPreview() {
    MoviClubTheme {
        CompletedGymExercisesSection(
            exercises = listOf(
                CompletedGymExercise(
                    exerciseId = "bench",
                    name = "Supino Reto com Barra",
                    primaryMuscle = "peito",
                    sets = listOf(
                        GymSetEntry(1, 60.0, 10, true),
                        GymSetEntry(2, 65.0, 8, true)
                    )
                )
            ),
            modifier = Modifier.padding(16.dp)
        )
    }
}
