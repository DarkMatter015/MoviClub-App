package com.moviclub.app.features.workout.routine

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.RoutineExerciseTemplate
import com.moviclub.app.core.domain.model.formatExerciseTag
import com.moviclub.app.core.theme.MoviClubTheme
import java.util.Locale

/**
 * Tela de criação e edição de fichas de academia.
 *
 * Permite definir nome, observações e montar a lista de exercícios com séries planejadas,
 * repetições alvo e carga inicial, selecionando itens do catálogo via [ExerciseCatalogPickerSheet].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GymRoutineEditorView(
    uiState: GymRoutineEditorUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (GymRoutineEditorAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.padding(bottom = 84.dp)
            )
        },
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        text = if (uiState.isEditing) "Editar Ficha" else "Nova Ficha",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (uiState.isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "routine_details") {
                        RoutineDetailsCard(
                            name = uiState.name,
                            notes = uiState.notes,
                            nameError = uiState.nameError,
                            onNameChange = { onAction(GymRoutineEditorAction.UpdateName(it)) },
                            onNotesChange = { onAction(GymRoutineEditorAction.UpdateNotes(it)) }
                        )
                    }

                    item(key = "exercises_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Exercícios (${uiState.exercises.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedButton(
                                onClick = { onAction(GymRoutineEditorAction.OpenExercisePicker) },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Adicionar Exercício",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (uiState.exercises.isEmpty()) {
                        item(key = "exercises_empty") {
                            EmptyRoutineExercisesCard(
                                onAddExercise = { onAction(GymRoutineEditorAction.OpenExercisePicker) }
                            )
                        }
                    } else {
                        itemsIndexed(
                            items = uiState.exercises,
                            key = { index, item -> "${item.exerciseId}_$index" }
                        ) { index, item ->
                            RoutineExerciseEditorCard(
                                exercise = item,
                                onIncrementSets = { onAction(GymRoutineEditorAction.IncrementSets(index)) },
                                onDecrementSets = { onAction(GymRoutineEditorAction.DecrementSets(index)) },
                                onRepsChange = { reps ->
                                    onAction(GymRoutineEditorAction.UpdateTargetReps(index, reps))
                                },
                                onWeightChange = { weight ->
                                    onAction(GymRoutineEditorAction.UpdateTargetWeightKg(index, weight))
                                },
                                onRemove = { onAction(GymRoutineEditorAction.RemoveExercise(index)) }
                            )
                        }
                    }
                }

                // Barra inferior fixa com gradiente para destacar o CTA de salvar sobre a lista rolável.
                val backgroundColor = MaterialTheme.colorScheme.background
                val fadeBrush = Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.34f to backgroundColor.copy(alpha = 0.88f),
                    0.68f to backgroundColor.copy(alpha = 0.98f),
                    1.0f to backgroundColor
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(fadeBrush)
                        .padding(start = 20.dp, end = 20.dp, top = 30.dp, bottom = 14.dp)
                ) {
                    Button(
                        onClick = { onAction(GymRoutineEditorAction.SaveRoutine) },
                        enabled = !uiState.isSaving && !uiState.isLoading,
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        )
                    ) {
                        if (uiState.isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onSecondary
                            )
                            Spacer(Modifier.width(10.dp))
                        }
                        Text(
                            text = "Salvar Ficha",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }

    if (uiState.isPickerOpen) {
        ExerciseCatalogPickerSheet(
            exercises = uiState.catalogExercises,
            searchQuery = uiState.searchQuery,
            selectedMuscleFilter = uiState.selectedMuscleFilter,
            selectedEquipmentFilter = uiState.selectedEquipmentFilter,
            muscleFilters = uiState.muscleFilters,
            equipmentFilters = uiState.equipmentFilters,
            isLoading = uiState.isCatalogLoading,
            alreadyAddedIds = uiState.exercises.map { it.exerciseId }.toSet(),
            onSearchQueryChange = { onAction(GymRoutineEditorAction.UpdateSearchQuery(it)) },
            onSelectMuscleFilter = { onAction(GymRoutineEditorAction.SelectMuscleFilter(it)) },
            onSelectEquipmentFilter = { onAction(GymRoutineEditorAction.SelectEquipmentFilter(it)) },
            onSelectExercise = { onAction(GymRoutineEditorAction.AddExercise(it)) },
            onDismiss = { onAction(GymRoutineEditorAction.DismissExercisePicker) }
        )
    }
}

@Composable
private fun RoutineDetailsCard(
    name: String,
    notes: String,
    nameError: String?,
    onNameChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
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
            OutlinedTextField(
                value = name,
                onValueChange = onNameChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Nome da ficha") },
                placeholder = { Text("Ex.: Treino A — Peito & Tríceps") },
                singleLine = true,
                isError = nameError != null,
                supportingText = nameError?.let { error -> { Text(error) } },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                )
            )

            OutlinedTextField(
                value = notes,
                onValueChange = onNotesChange,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Observações (opcional)") },
                placeholder = { Text("Ex.: Foco em cadência controlada") },
                maxLines = 3,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                )
            )
        }
    }
}

@Composable
private fun EmptyRoutineExercisesCard(
    onAddExercise: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onAddExercise,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.FitnessCenter,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Text(
                text = "Nenhum exercício adicionado",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Toque em \"+ Adicionar Exercício\" para escolher na biblioteca.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun RoutineExerciseEditorCard(
    exercise: RoutineExerciseTemplate,
    onIncrementSets: () -> Unit,
    onDecrementSets: () -> Unit,
    onRepsChange: (Int) -> Unit,
    onWeightChange: (Double) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Mantém texto local nos campos numéricos para evitar saltos de cursor durante a digitação.
    var repsText by remember(exercise.exerciseId) {
        mutableStateOf(if (exercise.targetReps > 0) exercise.targetReps.toString() else "")
    }
    var weightText by remember(exercise.exerciseId) {
        mutableStateOf(
            if (exercise.targetWeightKg > 0.0) formatWeightInput(exercise.targetWeightKg) else ""
        )
    }

    LaunchedEffect(exercise.targetReps) {
        val current = repsText.toIntOrNull() ?: 0
        if (current != exercise.targetReps && exercise.targetReps > 0) {
            repsText = exercise.targetReps.toString()
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ExerciseThumbnail(
                    imageUrl = exercise.imageUrl,
                    contentDescription = exercise.name,
                    modifier = Modifier.size(48.dp)
                )

                Column(modifier = Modifier.weight(1f)) {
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

                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Remover ${exercise.name}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Séries",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedIconButton(
                            onClick = onDecrementSets,
                            enabled = exercise.plannedSets > 1,
                            modifier = Modifier.size(34.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Remove,
                                contentDescription = "Diminuir séries",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = "${exercise.plannedSets}",
                            style = MoviClubTheme.telemetry.medium,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        OutlinedIconButton(
                            onClick = onIncrementSets,
                            modifier = Modifier.size(34.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Aumentar séries",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = repsText,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }.take(3)
                        repsText = digits
                        onRepsChange(digits.toIntOrNull() ?: 0)
                    },
                    modifier = Modifier.weight(1f),
                    label = { Text("Reps alvo") },
                    singleLine = true,
                    textStyle = MoviClubTheme.telemetry.medium,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )

                OutlinedTextField(
                    value = weightText,
                    onValueChange = { raw ->
                        val sanitized = sanitizeDecimalInput(raw)
                        weightText = sanitized
                        onWeightChange(sanitized.replace(',', '.').toDoubleOrNull() ?: 0.0)
                    },
                    modifier = Modifier.weight(1f),
                    label = { Text("Carga (kg)") },
                    placeholder = { Text("0") },
                    singleLine = true,
                    textStyle = MoviClubTheme.telemetry.medium,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )
            }
        }
    }
}

private fun sanitizeDecimalInput(raw: String): String {
    val builder = StringBuilder()
    var hasDecimal = false
    for (ch in raw) {
        when {
            ch.isDigit() -> builder.append(ch)
            (ch == '.' || ch == ',') && !hasDecimal -> {
                builder.append('.')
                hasDecimal = true
            }
        }
    }
    return builder.toString().take(6)
}

private fun formatWeightInput(weightKg: Double): String =
    if (weightKg % 1.0 == 0.0) {
        weightKg.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", weightKg)
    }

@Preview(showBackground = true)
@Composable
private fun GymRoutineEditorViewPreview() {
    MoviClubTheme {
        GymRoutineEditorView(
            uiState = GymRoutineEditorUiState(
                name = "Treino A — Peito & Tríceps",
                notes = "Intervalo de 90s",
                exercises = listOf(
                    RoutineExerciseTemplate(
                        exerciseId = "1",
                        name = "Supino Reto com Barra",
                        primaryMuscle = "peito",
                        equipment = "barra",
                        plannedSets = 4,
                        targetReps = 10,
                        targetWeightKg = 60.0
                    ),
                    RoutineExerciseTemplate(
                        exerciseId = "2",
                        name = "Tríceps Pulley",
                        primaryMuscle = "triceps",
                        equipment = "cabo",
                        plannedSets = 3,
                        targetReps = 12,
                        targetWeightKg = 25.0
                    )
                )
            ),
            snackbarHostState = SnackbarHostState(),
            onAction = {},
            onNavigateBack = {}
        )
    }
}
