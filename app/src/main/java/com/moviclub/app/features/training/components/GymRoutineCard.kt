package com.moviclub.app.features.training.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.GymRoutine
import com.moviclub.app.core.domain.model.RoutineExerciseTemplate
import com.moviclub.app.core.theme.MoviClubTheme

/**
 * Card resumido de uma ficha de academia salva, com contagem de exercícios/séries,
 * prévia dos primeiros itens, menu contextual (editar/excluir) e CTA direto para iniciar.
 */
@Composable
fun GymRoutineCard(
    routine: GymRoutine,
    onStartRoutine: () -> Unit,
    onEditRoutine: () -> Unit,
    onDeleteRoutine: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val totalSets = routine.exercises.sumOf { it.plannedSets }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = routine.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = CircleShape
                    ) {
                        Text(
                            text = "${routine.exercises.size} exercícios • $totalSets séries",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            style = MoviClubTheme.telemetry.small,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "Opções da ficha",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        DropdownMenuItem(
                            text = { Text("Editar ficha") },
                            onClick = {
                                menuExpanded = false
                                onEditRoutine()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Excluir ficha",
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onDeleteRoutine()
                            }
                        )
                    }
                }
            }

            if (routine.exercises.isNotEmpty()) {
                // Exibe apenas os 3 primeiros exercícios na prévia para manter altura uniforme no carrossel/lista.
                val previewText = routine.exercises
                    .take(3)
                    .joinToString(" • ") { "${it.plannedSets}× ${it.name}" }
                val remaining = (routine.exercises.size - 3).coerceAtLeast(0)
                val fullPreview = if (remaining > 0) "$previewText e +$remaining" else previewText

                Text(
                    text = fullPreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (routine.notes.isNotBlank()) {
                Text(
                    text = routine.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onStartRoutine,
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Outlined.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Iniciar Ficha",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun GymRoutineCardPreview() {
    MoviClubTheme {
        GymRoutineCard(
            routine = GymRoutine(
                id = "r1",
                uid = "u1",
                name = "Treino A — Peito & Tríceps",
                notes = "Descanso de 90s entre séries",
                exercises = listOf(
                    RoutineExerciseTemplate("1", "Supino Reto com Barra", "peito", "barra", plannedSets = 4),
                    RoutineExerciseTemplate("2", "Supino Inclinado", "peito", "halteres", plannedSets = 3),
                    RoutineExerciseTemplate("3", "Tríceps Pulley", "triceps", "cabo", plannedSets = 3),
                    RoutineExerciseTemplate("4", "Crucifixo", "peito", "maquina", plannedSets = 3)
                )
            ),
            onStartRoutine = {},
            onEditRoutine = {},
            onDeleteRoutine = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
