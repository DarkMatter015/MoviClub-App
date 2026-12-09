package com.moviclub.app.features.workout.active.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.CompletedGymExercise
import com.moviclub.app.core.domain.model.GymSetEntry
import com.moviclub.app.core.domain.model.formatExerciseTag
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.workout.components.formatCompactWeight
import com.moviclub.app.features.workout.routine.ExerciseThumbnail

/**
 * Card expansível estilo Hevy para registro de séries durante o treino de academia.
 *
 * Exibe cabeçalho com miniatura, progresso de séries concluídas, tabela editável de
 * `SÉRIE | ANTERIOR | KG | REPS | ✓` e ações para adicionar ou remover séries.
 */
@Composable
fun HevyGymExerciseCard(
    exercise: CompletedGymExercise,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onRemoveExercise: () -> Unit,
    onToggleSetComplete: (setIndex: Int) -> Unit,
    onUpdateSetWeight: (setIndex: Int, weightKg: Double) -> Unit,
    onUpdateSetReps: (setIndex: Int, reps: Int) -> Unit,
    onAddSet: () -> Unit,
    onRemoveSet: (setIndex: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val allDone = exercise.sets.isNotEmpty() && exercise.completedSetsCount == exercise.sets.size

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (allDone) MoviClubTheme.colors.success else MaterialTheme.colorScheme.outline
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Accordion Header (tap anywhere to expand/collapse)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ExerciseThumbnail(
                    imageUrl = exercise.imageUrl,
                    contentDescription = exercise.name,
                    modifier = Modifier.size(44.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = exercise.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = buildList {
                        add(formatExerciseTag(exercise.primaryMuscle))
                        exercise.equipment?.takeIf { it.isNotBlank() }?.let { add(formatExerciseTag(it)) }
                    }.joinToString(" • ")
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    color = if (allDone) {
                        MoviClubTheme.colors.successContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = CircleShape
                ) {
                    Text(
                        text = "${exercise.completedSetsCount}/${exercise.sets.size} ✓",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MoviClubTheme.telemetry.small,
                        color = if (allDone) {
                            MoviClubTheme.colors.success
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                Icon(
                    imageVector = if (isExpanded) {
                        Icons.Outlined.KeyboardArrowUp
                    } else {
                        Icons.Outlined.KeyboardArrowDown
                    },
                    contentDescription = if (isExpanded) "Recolher séries" else "Expandir séries",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "Opções do exercício",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "Remover exercício",
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onRemoveExercise()
                            }
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    // Table header: SÉRIE | ANTERIOR | KG | REPS | ✓
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HeaderCell("SÉRIE", Modifier.width(38.dp))
                        HeaderCell("ANTERIOR", Modifier.weight(1f))
                        HeaderCell("KG", Modifier.width(64.dp))
                        HeaderCell("REPS", Modifier.width(56.dp))
                        HeaderCell("✓", Modifier.width(38.dp))
                        Spacer(Modifier.width(28.dp))
                    }

                    exercise.sets.forEachIndexed { setIndex, set ->
                        GymSetRow(
                            exerciseId = exercise.exerciseId,
                            set = set,
                            onWeightChange = { weight -> onUpdateSetWeight(setIndex, weight) },
                            onRepsChange = { reps -> onUpdateSetReps(setIndex, reps) },
                            onToggleComplete = { onToggleSetComplete(setIndex) },
                            onRemoveSet = { onRemoveSet(setIndex) }
                        )
                        if (setIndex < exercise.sets.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onAddSet,
                            modifier = Modifier.fillMaxWidth().height(42.dp),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Adicionar Série",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(label: String, modifier: Modifier = Modifier) {
    Text(
        text = label,
        modifier = modifier,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        maxLines = 1
    )
}

@Composable
private fun GymSetRow(
    exerciseId: String,
    set: GymSetEntry,
    onWeightChange: (Double) -> Unit,
    onRepsChange: (Int) -> Unit,
    onToggleComplete: () -> Unit,
    onRemoveSet: () -> Unit
) {
    // Estado local de texto evita cursor pulando/perda de separador decimal durante digitação em tempo real.
    var weightText by remember(exerciseId, set.setNumber) {
        mutableStateOf(if (set.weightKg > 0.0) formatCompactWeight(set.weightKg) else "")
    }
    var repsText by remember(exerciseId, set.setNumber) {
        mutableStateOf(if (set.reps > 0) set.reps.toString() else "")
    }

    // Sincroniza alterações externas preservando separador decimal recém-digitado ("60." ou "60,").
    LaunchedEffect(set.weightKg) {
        val parsed = weightText.replace(',', '.').toDoubleOrNull() ?: 0.0
        val hasTrailingSeparator = weightText.endsWith('.') || weightText.endsWith(',')
        if (parsed != set.weightKg && !hasTrailingSeparator) {
            weightText = if (set.weightKg > 0.0) formatCompactWeight(set.weightKg) else ""
        }
    }

    LaunchedEffect(set.reps) {
        val parsed = repsText.toIntOrNull() ?: 0
        if (parsed != set.reps) {
            repsText = if (set.reps > 0) set.reps.toString() else ""
        }
    }

    val rowBackground = if (set.isCompleted) {
        MoviClubTheme.colors.successContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBackground)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${set.setNumber}",
            modifier = Modifier.width(38.dp),
            style = MoviClubTheme.telemetry.medium,
            textAlign = TextAlign.Center,
            color = if (set.isCompleted) {
                MoviClubTheme.colors.success
            } else {
                MaterialTheme.colorScheme.onSurface
            }
        )

        val previousLabel = if (set.previousWeightKg != null && set.previousReps != null) {
            "${formatCompactWeight(set.previousWeightKg)}×${set.previousReps}"
        } else {
            "—"
        }
        Text(
            text = previousLabel,
            modifier = Modifier.weight(1f),
            style = MoviClubTheme.telemetry.small,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        CompactSetInput(
            value = weightText,
            placeholder = "0",
            keyboardType = KeyboardType.Decimal,
            onValueChange = { raw ->
                val sanitized = sanitizeWeight(raw)
                weightText = sanitized
                onWeightChange(sanitized.replace(',', '.').toDoubleOrNull() ?: 0.0)
            },
            modifier = Modifier.width(64.dp)
        )

        CompactSetInput(
            value = repsText,
            placeholder = "0",
            keyboardType = KeyboardType.Number,
            onValueChange = { raw ->
                val digits = raw.filter { it.isDigit() }.take(3)
                repsText = digits
                onRepsChange(digits.toIntOrNull() ?: 0)
            },
            modifier = Modifier.width(56.dp)
        )

        Box(
            modifier = Modifier
                .size(width = 38.dp, height = 34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (set.isCompleted) {
                        MoviClubTheme.colors.successContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                )
                .border(
                    width = 1.dp,
                    color = if (set.isCompleted) {
                        MoviClubTheme.colors.success
                    } else {
                        MaterialTheme.colorScheme.outline
                    },
                    shape = RoundedCornerShape(10.dp)
                )
                .clickable(onClick = onToggleComplete),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = if (set.isCompleted) "Série concluída" else "Concluir série",
                modifier = Modifier.size(18.dp),
                tint = if (set.isCompleted) {
                    MoviClubTheme.colors.success
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }

        IconButton(
            onClick = onRemoveSet,
            modifier = Modifier.size(28.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Remover série ${set.setNumber}",
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CompactSetInput(
    value: String,
    placeholder: String,
    keyboardType: KeyboardType,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = MoviClubTheme.telemetry.medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                textAlign = TextAlign.Center
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = MoviClubTheme.telemetry.medium.copy(
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            ),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Mantém apenas dígitos e no máximo um separador decimal (`.` ou `,`), limitado a 6 caracteres. */
private fun sanitizeWeight(raw: String): String {
    val builder = StringBuilder()
    var hasDecimal = false
    for (ch in raw) {
        when {
            ch.isDigit() -> builder.append(ch)
            (ch == '.' || ch == ',') && !hasDecimal -> {
                builder.append(ch)
                hasDecimal = true
            }
        }
    }
    return builder.toString().take(6)
}

@Preview(showBackground = true)
@Composable
private fun HevyGymExerciseCardPreview() {
    MoviClubTheme {
        HevyGymExerciseCard(
            exercise = CompletedGymExercise(
                exerciseId = "bench_press",
                name = "Supino Reto com Barra",
                primaryMuscle = "peito",
                equipment = "barra",
                sets = listOf(
                    GymSetEntry(1, weightKg = 60.0, reps = 10, isCompleted = true, previousWeightKg = 57.5, previousReps = 10),
                    GymSetEntry(2, weightKg = 60.0, reps = 10, isCompleted = true, previousWeightKg = 57.5, previousReps = 10),
                    GymSetEntry(3, weightKg = 62.5, reps = 8, isCompleted = false, previousWeightKg = 60.0, previousReps = 8)
                )
            ),
            isExpanded = true,
            onToggleExpand = {},
            onRemoveExercise = {},
            onToggleSetComplete = {},
            onUpdateSetWeight = { _, _ -> },
            onUpdateSetReps = { _, _ -> },
            onAddSet = {},
            onRemoveSet = {},
            modifier = Modifier.padding(16.dp)
        )
    }
}
