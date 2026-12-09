package com.moviclub.app.features.workout.routine

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.moviclub.app.core.domain.model.CatalogExercise
import com.moviclub.app.core.domain.model.formatExerciseTag
import com.moviclub.app.core.theme.MoviClubTheme

/**
 * BottomSheet de seleção de exercícios do catálogo PT-BR (873 exercícios).
 *
 * Oferece busca textual, filtros combináveis por grupo muscular e equipamento, indicação visual
 * de itens já presentes na ficha e diálogo de inspeção com imagens demonstrativas e execução.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseCatalogPickerSheet(
    exercises: List<CatalogExercise>,
    searchQuery: String,
    selectedMuscleFilter: String?,
    selectedEquipmentFilter: String?,
    muscleFilters: List<String>,
    equipmentFilters: List<String>,
    isLoading: Boolean,
    alreadyAddedIds: Set<String> = emptySet(),
    onSearchQueryChange: (String) -> Unit,
    onSelectMuscleFilter: (String?) -> Unit,
    onSelectEquipmentFilter: (String?) -> Unit,
    onSelectExercise: (CatalogExercise) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Abre expandido por padrão para facilitar a rolagem imediata pela lista extensa do catálogo.
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var inspectedExercise by remember { mutableStateOf<CatalogExercise?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        ExerciseCatalogPickerContent(
            exercises = exercises,
            searchQuery = searchQuery,
            selectedMuscleFilter = selectedMuscleFilter,
            selectedEquipmentFilter = selectedEquipmentFilter,
            muscleFilters = muscleFilters,
            equipmentFilters = equipmentFilters,
            isLoading = isLoading,
            alreadyAddedIds = alreadyAddedIds,
            onSearchQueryChange = onSearchQueryChange,
            onSelectMuscleFilter = onSelectMuscleFilter,
            onSelectEquipmentFilter = onSelectEquipmentFilter,
            onSelectExercise = onSelectExercise,
            onInspectExercise = { inspectedExercise = it },
            onDismiss = onDismiss
        )
    }

    inspectedExercise?.let { exercise ->
        ExerciseDetailDialog(
            exercise = exercise,
            isAdded = exercise.id in alreadyAddedIds,
            onAdd = {
                onSelectExercise(exercise)
                inspectedExercise = null
            },
            onDismiss = { inspectedExercise = null }
        )
    }
}

@Composable
private fun ExerciseCatalogPickerContent(
    exercises: List<CatalogExercise>,
    searchQuery: String,
    selectedMuscleFilter: String?,
    selectedEquipmentFilter: String?,
    muscleFilters: List<String>,
    equipmentFilters: List<String>,
    isLoading: Boolean,
    alreadyAddedIds: Set<String>,
    onSearchQueryChange: (String) -> Unit,
    onSelectMuscleFilter: (String?) -> Unit,
    onSelectEquipmentFilter: (String?) -> Unit,
    onSelectExercise: (CatalogExercise) -> Unit,
    onInspectExercise: (CatalogExercise) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(0.9f)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "BIBLIOTECA DE EXERCÍCIOS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Adicionar exercício",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Outlined.Close, contentDescription = "Fechar")
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            placeholder = { Text("Buscar por nome ou músculo...") },
            leadingIcon = {
                Icon(Icons.Outlined.Search, contentDescription = null)
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Limpar busca")
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline
            )
        )

        if (muscleFilters.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "muscle_all") {
                    CatalogFilterChip(
                        label = "Todos músculos",
                        selected = selectedMuscleFilter == null,
                        onClick = { onSelectMuscleFilter(null) }
                    )
                }
                items(items = muscleFilters, key = { "muscle_$it" }) { muscle ->
                    CatalogFilterChip(
                        label = formatExerciseTag(muscle),
                        selected = selectedMuscleFilter == muscle,
                        onClick = {
                            onSelectMuscleFilter(if (selectedMuscleFilter == muscle) null else muscle)
                        }
                    )
                }
            }
        }

        if (equipmentFilters.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "equip_all") {
                    CatalogFilterChip(
                        label = "Todos equip.",
                        selected = selectedEquipmentFilter == null,
                        onClick = { onSelectEquipmentFilter(null) }
                    )
                }
                items(items = equipmentFilters, key = { "equip_$it" }) { equip ->
                    CatalogFilterChip(
                        label = formatExerciseTag(equip),
                        selected = selectedEquipmentFilter == equip,
                        onClick = {
                            onSelectEquipmentFilter(if (selectedEquipmentFilter == equip) null else equip)
                        }
                    )
                }
            }
        }

        when {
            isLoading -> {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                }
            }

            exercises.isEmpty() -> {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Nenhum exercício encontrado para esse filtro.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(items = exercises, key = { it.id }) { exercise ->
                        ExerciseCatalogRow(
                            exercise = exercise,
                            isAdded = exercise.id in alreadyAddedIds,
                            onSelect = { onSelectExercise(exercise) },
                            onInspect = { onInspectExercise(exercise) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        shape = CircleShape,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseCatalogRow(
    exercise: CatalogExercise,
    isAdded: Boolean,
    onSelect: () -> Unit,
    onInspect: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onSelect,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isAdded) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExerciseThumbnail(
                imageUrl = exercise.thumbnailUrl,
                contentDescription = exercise.name,
                modifier = Modifier.size(54.dp)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = exercise.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TagPill(text = exercise.primaryMuscleDisplay)
                    exercise.equipmentDisplay?.let { TagPill(text = it) }
                    if (isAdded) {
                        Surface(
                            color = MoviClubTheme.colors.successContainer,
                            shape = CircleShape
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = MoviClubTheme.colors.success
                                )
                                Text(
                                    text = "Na ficha",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MoviClubTheme.colors.success,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            IconButton(onClick = onInspect) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = "Ver instruções de ${exercise.name}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Miniatura do exercício com ícone de fallback exibido abaixo da imagem assíncrona enquanto carrega. */
@Composable
internal fun ExerciseThumbnail(
    imageUrl: String?,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Outlined.FitnessCenter,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun TagPill(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = CircleShape
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Modal com detalhes anatômicos, imagens demonstrativas e passos de execução do exercício. */
@Composable
private fun ExerciseDetailDialog(
    exercise: CatalogExercise,
    isAdded: Boolean,
    onAdd: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = exercise.name,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TagPill(text = exercise.primaryMuscleDisplay)
                    exercise.equipmentDisplay?.let { TagPill(text = it) }
                    exercise.level?.takeIf { it.isNotBlank() }?.let {
                        TagPill(text = formatExerciseTag(it))
                    }
                }

                val demoImages = exercise.imageUrls.take(2)
                if (demoImages.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        demoImages.forEachIndexed { idx, url ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(130.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FitnessCenter,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                AsyncImage(
                                    model = url,
                                    contentDescription = "${exercise.name} demonstração ${idx + 1}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }

                if (exercise.secondaryMuscles.isNotEmpty()) {
                    val secondaryText = exercise.secondaryMuscles.joinToString(", ") { formatExerciseTag(it) }
                    Text(
                        text = "Músculos secundários: $secondaryText",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (exercise.instructions.isNotEmpty()) {
                    Text(
                        text = "Execução",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        exercise.instructions.forEachIndexed { idx, step ->
                            Text(
                                text = "${idx + 1}. $step",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onAdd,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary
                )
            ) {
                Text(if (isAdded) "Adicionar novamente" else "Adicionar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        }
    )
}

@Preview(showBackground = true)
@Composable
private fun ExerciseCatalogPickerContentPreview() {
    MoviClubTheme {
        ExerciseCatalogPickerContent(
            exercises = listOf(
                CatalogExercise(
                    id = "bench_press",
                    name = "Supino Reto com Barra",
                    primaryMuscles = listOf("peito"),
                    secondaryMuscles = listOf("triceps", "ombros"),
                    equipment = "barra",
                    level = "intermediario",
                    category = "forca",
                    instructions = listOf("Deite no banco plano.", "Desça a barra até o peito."),
                    imageUrls = emptyList()
                ),
                CatalogExercise(
                    id = "squat",
                    name = "Agachamento Livre",
                    primaryMuscles = listOf("quadriceps"),
                    secondaryMuscles = listOf("gluteos"),
                    equipment = "barra",
                    level = "intermediario",
                    category = "forca",
                    instructions = emptyList(),
                    imageUrls = emptyList()
                )
            ),
            searchQuery = "",
            selectedMuscleFilter = null,
            selectedEquipmentFilter = null,
            muscleFilters = listOf("peito", "costas", "quadriceps"),
            equipmentFilters = listOf("barra", "halteres"),
            isLoading = false,
            alreadyAddedIds = setOf("bench_press"),
            onSearchQueryChange = {},
            onSelectMuscleFilter = {},
            onSelectEquipmentFilter = {},
            onSelectExercise = {},
            onInspectExercise = {},
            onDismiss = {}
        )
    }
}
