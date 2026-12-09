package com.moviclub.app.features.workout.routine

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.repository.ExerciseCatalogRepository
import com.moviclub.app.core.data.repository.WorkoutRepository
import com.moviclub.app.core.domain.model.CatalogExercise
import com.moviclub.app.core.domain.model.RoutineExerciseTemplate
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel do editor de fichas de academia estilo Hevy.
 *
 * Suporta criação (`routineId == null`) e edição de fichas existentes, carregando filtros e
 * resultados do catálogo JSON em PT-BR (873 exercícios) via [ExerciseCatalogRepository] e
 * persistindo a ficha no [WorkoutRepository].
 */
@HiltViewModel
class GymRoutineEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val workoutRepository: WorkoutRepository,
    private val exerciseCatalogRepository: ExerciseCatalogRepository
) : ViewModel() {

    private val routineId: String? = savedStateHandle.get<String>("routineId")

    private val _uiState = MutableStateFlow(
        GymRoutineEditorUiState(
            routineId = routineId,
            isEditing = routineId != null,
            isLoading = routineId != null
        )
    )
    val uiState: StateFlow<GymRoutineEditorUiState> = _uiState.asStateFlow()

    private val _effects = Channel<GymRoutineEditorEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var catalogSearchJob: Job? = null

    init {
        loadInitialData()
    }

    /** Carrega a ficha existente (em modo edição) e inicializa filtros/lista do catálogo de exercícios. */
    private fun loadInitialData() {
        viewModelScope.launch {
            if (routineId != null) {
                val routine = workoutRepository.getGymRoutineById(routineId)
                if (routine != null) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            name = routine.name,
                            notes = routine.notes,
                            exercises = routine.exercises
                        )
                    }
                } else {
                    _uiState.update { it.copy(isLoading = false) }
                    _effects.send(GymRoutineEditorEffect.ShowMessage("Ficha não encontrada."))
                }
            }

            val muscles = exerciseCatalogRepository.getMuscleFilters()
            val equipments = exerciseCatalogRepository.getEquipmentFilters()
            _uiState.update {
                it.copy(
                    muscleFilters = muscles,
                    equipmentFilters = equipments
                )
            }
            refreshCatalogSearch()
        }
    }

    fun onAction(action: GymRoutineEditorAction) {
        when (action) {
            is GymRoutineEditorAction.UpdateName -> {
                _uiState.update { it.copy(name = action.name, nameError = null) }
            }

            is GymRoutineEditorAction.UpdateNotes -> {
                _uiState.update { it.copy(notes = action.notes) }
            }

            GymRoutineEditorAction.OpenExercisePicker -> {
                _uiState.update { it.copy(isPickerOpen = true) }
                refreshCatalogSearch()
            }

            GymRoutineEditorAction.DismissExercisePicker -> {
                _uiState.update { it.copy(isPickerOpen = false) }
            }

            is GymRoutineEditorAction.UpdateSearchQuery -> {
                _uiState.update { it.copy(searchQuery = action.query) }
                refreshCatalogSearch()
            }

            is GymRoutineEditorAction.SelectMuscleFilter -> {
                _uiState.update { it.copy(selectedMuscleFilter = action.muscle) }
                refreshCatalogSearch()
            }

            is GymRoutineEditorAction.SelectEquipmentFilter -> {
                _uiState.update { it.copy(selectedEquipmentFilter = action.equipment) }
                refreshCatalogSearch()
            }

            is GymRoutineEditorAction.AddExercise -> {
                addExerciseFromCatalog(action.exercise)
            }

            is GymRoutineEditorAction.RemoveExercise -> {
                _uiState.update { state ->
                    if (action.index !in state.exercises.indices) state
                    else state.copy(
                        exercises = state.exercises.toMutableList().apply { removeAt(action.index) }
                    )
                }
            }

            is GymRoutineEditorAction.IncrementSets -> {
                updateExerciseAt(action.index) { item ->
                    item.copy(plannedSets = (item.plannedSets + 1).coerceAtMost(MAX_PLANNED_SETS))
                }
            }

            is GymRoutineEditorAction.DecrementSets -> {
                updateExerciseAt(action.index) { item ->
                    item.copy(plannedSets = (item.plannedSets - 1).coerceAtLeast(1))
                }
            }

            is GymRoutineEditorAction.UpdateTargetReps -> {
                updateExerciseAt(action.index) { item ->
                    item.copy(targetReps = action.reps.coerceIn(0, 999))
                }
            }

            is GymRoutineEditorAction.UpdateTargetWeightKg -> {
                updateExerciseAt(action.index) { item ->
                    item.copy(targetWeightKg = action.weightKg.coerceIn(0.0, 999.0))
                }
            }

            GymRoutineEditorAction.SaveRoutine -> saveRoutine()
        }
    }

    /** Converte um exercício do catálogo em template de ficha com valores iniciais padrão (3×10). */
    private fun addExerciseFromCatalog(exercise: CatalogExercise) {
        val template = RoutineExerciseTemplate(
            exerciseId = exercise.id,
            name = exercise.name,
            primaryMuscle = exercise.primaryMuscles.firstOrNull() ?: "geral",
            equipment = exercise.equipment,
            imageUrl = exercise.imageUrls.firstOrNull(),
            plannedSets = 3,
            targetReps = 10,
            targetWeightKg = 0.0
        )
        _uiState.update { state ->
            state.copy(
                exercises = state.exercises + template,
                isPickerOpen = false
            )
        }
    }

    private inline fun updateExerciseAt(
        index: Int,
        transform: (RoutineExerciseTemplate) -> RoutineExerciseTemplate
    ) {
        _uiState.update { state ->
            if (index !in state.exercises.indices) {
                state
            } else {
                val updated = state.exercises.toMutableList()
                updated[index] = transform(updated[index])
                state.copy(exercises = updated)
            }
        }
    }

    /** Cancela buscas anteriores no catálogo para evitar que resultados antigos sobrescrevam os atuais. */
    private fun refreshCatalogSearch() {
        catalogSearchJob?.cancel()
        catalogSearchJob = viewModelScope.launch {
            val snapshot = _uiState.value
            _uiState.update { it.copy(isCatalogLoading = true) }
            val results = exerciseCatalogRepository.searchExercises(
                query = snapshot.searchQuery,
                muscleFilter = snapshot.selectedMuscleFilter,
                equipmentFilter = snapshot.selectedEquipmentFilter
            )
            _uiState.update {
                it.copy(
                    catalogExercises = results,
                    isCatalogLoading = false
                )
            }
        }
    }

    /** Valida nome obrigatório e ao menos 1 exercício antes de persistir a ficha no repositório. */
    private fun saveRoutine() {
        val snapshot = _uiState.value
        val cleanedName = snapshot.name.trim()
        if (cleanedName.isEmpty()) {
            _uiState.update { it.copy(nameError = "Informe um nome para a ficha.") }
            return
        }
        if (snapshot.exercises.isEmpty()) {
            viewModelScope.launch {
                _effects.send(GymRoutineEditorEffect.ShowMessage("Adicione pelo menos 1 exercício à ficha."))
            }
            return
        }

        if (snapshot.isSaving) return
        _uiState.update { it.copy(isSaving = true) }

        viewModelScope.launch {
            val result = workoutRepository.saveGymRoutine(
                name = cleanedName,
                notes = snapshot.notes.trim(),
                exercises = snapshot.exercises,
                existingId = routineId
            )
            _uiState.update { it.copy(isSaving = false) }
            result.fold(
                onSuccess = {
                    _effects.send(GymRoutineEditorEffect.RoutineSaved)
                },
                onFailure = { error ->
                    _effects.send(
                        GymRoutineEditorEffect.ShowMessage(
                            error.message ?: "Não foi possível salvar a ficha."
                        )
                    )
                }
            )
        }
    }

    private companion object {
        const val MAX_PLANNED_SETS = 20
    }
}
