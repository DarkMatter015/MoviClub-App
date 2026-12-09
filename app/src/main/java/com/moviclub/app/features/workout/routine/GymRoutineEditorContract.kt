package com.moviclub.app.features.workout.routine

import androidx.compose.runtime.Immutable
import com.moviclub.app.core.domain.model.CatalogExercise
import com.moviclub.app.core.domain.model.RoutineExerciseTemplate

/**
 * Estado do editor de fichas de academia, unificando campos da ficha (`name`, `notes`,
 * `exercises`) e estado do seletor modal conectado ao catálogo PT-BR de exercícios.
 */
@Immutable
data class GymRoutineEditorUiState(
    val routineId: String? = null,
    val isEditing: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val name: String = "",
    val notes: String = "",
    val exercises: List<RoutineExerciseTemplate> = emptyList(),
    val isPickerOpen: Boolean = false,
    val searchQuery: String = "",
    val selectedMuscleFilter: String? = null,
    val selectedEquipmentFilter: String? = null,
    val muscleFilters: List<String> = emptyList(),
    val equipmentFilters: List<String> = emptyList(),
    val catalogExercises: List<CatalogExercise> = emptyList(),
    val isCatalogLoading: Boolean = false,
    val nameError: String? = null
)

/** Ações de edição de ficha, configuração de séries/cargas e busca no catálogo de exercícios. */
sealed interface GymRoutineEditorAction {
    data class UpdateName(val name: String) : GymRoutineEditorAction
    data class UpdateNotes(val notes: String) : GymRoutineEditorAction
    data object OpenExercisePicker : GymRoutineEditorAction
    data object DismissExercisePicker : GymRoutineEditorAction
    data class UpdateSearchQuery(val query: String) : GymRoutineEditorAction
    data class SelectMuscleFilter(val muscle: String?) : GymRoutineEditorAction
    data class SelectEquipmentFilter(val equipment: String?) : GymRoutineEditorAction
    data class AddExercise(val exercise: CatalogExercise) : GymRoutineEditorAction
    data class RemoveExercise(val index: Int) : GymRoutineEditorAction
    data class IncrementSets(val index: Int) : GymRoutineEditorAction
    data class DecrementSets(val index: Int) : GymRoutineEditorAction
    data class UpdateTargetReps(val index: Int, val reps: Int) : GymRoutineEditorAction
    data class UpdateTargetWeightKg(val index: Int, val weightKg: Double) : GymRoutineEditorAction
    data object SaveRoutine : GymRoutineEditorAction
}

/** Efeitos únicos de conclusão de salvamento e exibição de mensagens de validação/erro. */
sealed interface GymRoutineEditorEffect {
    data object RoutineSaved : GymRoutineEditorEffect
    data class ShowMessage(val message: String) : GymRoutineEditorEffect
}
