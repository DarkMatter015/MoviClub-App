package com.moviclub.app.features.workout.routine

import androidx.compose.runtime.Immutable
import com.moviclub.app.core.domain.model.CatalogExercise
import com.moviclub.app.core.domain.model.RoutineExerciseTemplate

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

sealed interface GymRoutineEditorEffect {
    data object RoutineSaved : GymRoutineEditorEffect
    data class ShowMessage(val message: String) : GymRoutineEditorEffect
}
