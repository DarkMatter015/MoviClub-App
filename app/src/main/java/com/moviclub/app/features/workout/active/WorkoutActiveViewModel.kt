package com.moviclub.app.features.workout.active

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.BuildConfig
import com.moviclub.app.core.data.repository.ExerciseCatalogRepository
import com.moviclub.app.core.data.repository.WorkoutRepository
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.CatalogExercise
import com.moviclub.app.core.domain.model.CompletedGymExercise
import com.moviclub.app.core.domain.model.GymSetEntry
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.hardware.ActiveWorkoutSession
import com.moviclub.app.core.hardware.WorkoutSessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel da tela de treino ativo.
 *
 * Faz a ponte entre o [WorkoutSessionManager] (estado persistente da sessão em andamento)
 * e a UI, aplicando a regra de duração mínima antes de finalizar e gerenciando a edição
 * em tempo real de séries/cargas e busca no catálogo de exercícios durante treinos de academia.
 */
@HiltViewModel
class WorkoutActiveViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val workoutSessionManager: WorkoutSessionManager,
    private val workoutRepository: WorkoutRepository,
    private val exerciseCatalogRepository: ExerciseCatalogRepository
) : ViewModel() {

    private val initialModality: Modality = Modality.fromNameOrDefault(
        savedStateHandle.get<String>("modality")
    )
    private val initialRoutineId: String? = savedStateHandle.get<String>("routineId")

    // Em builds DEBUG a duração mínima é reduzida (60s) para facilitar testes manuais de ponta a ponta.
    private val minWorkoutSeconds: Long = if (BuildConfig.DEBUG) {
        GameRules.DEBUG_MINIMUM_WORKOUT_SECONDS
    } else {
        GameRules.MINIMUM_WORKOUT_SECONDS
    }

    private data class LocalActiveState(
        val showShortWorkoutDialog: Boolean = false,
        val isFinishing: Boolean = false,
        val collapsedExerciseKeys: Set<String> = emptySet(),
        val isPickerOpen: Boolean = false,
        val searchQuery: String = "",
        val selectedMuscleFilter: String? = null,
        val selectedEquipmentFilter: String? = null,
        val muscleFilters: List<String> = emptyList(),
        val equipmentFilters: List<String> = emptyList(),
        val catalogExercises: List<CatalogExercise> = emptyList(),
        val isCatalogLoading: Boolean = false
    )

    private val localState = MutableStateFlow(LocalActiveState())
    private val _effects = Channel<WorkoutActiveEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var catalogSearchJob: Job? = null

    init {
        if (initialModality == Modality.GYM) {
            loadCatalogFilters()
        }
    }

    val uiState: StateFlow<WorkoutActiveUiState> = combine(
        workoutSessionManager.session,
        localState
    ) { session, local ->
        mapToUiState(session, local)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WorkoutActiveUiState(
            modality = initialModality,
            minWorkoutSeconds = minWorkoutSeconds
        )
    )

    /**
     * Garante que exista uma sessão ativa no [WorkoutSessionManager]; se o usuário retornou a um
     * treino minimizado, apenas atualiza as flags de permissão sem reiniciar a sessão.
     */
    fun ensureSessionStarted(
        hasLocationPermission: Boolean,
        hasActivityPermission: Boolean
    ) {
        if (workoutSessionManager.session.value != null) {
            workoutSessionManager.refreshTrackingPermissions(
                hasLocationPermission = hasLocationPermission,
                hasActivityPermission = hasActivityPermission
            )
            return
        }
        viewModelScope.launch {
            workoutSessionManager.startSession(
                modality = initialModality,
                routineId = initialRoutineId,
                hasLocationPermission = hasLocationPermission,
                hasActivityPermission = hasActivityPermission
            )
        }
    }

    fun refreshTrackingPermissions(
        hasLocationPermission: Boolean,
        hasActivityPermission: Boolean
    ) {
        workoutSessionManager.refreshTrackingPermissions(
            hasLocationPermission = hasLocationPermission,
            hasActivityPermission = hasActivityPermission
        )
    }

    fun onAction(action: WorkoutActiveAction) {
        when (action) {
            WorkoutActiveAction.Minimize -> {
                viewModelScope.launch { _effects.send(WorkoutActiveEffect.Minimized) }
            }

            WorkoutActiveAction.TogglePause -> {
                workoutSessionManager.togglePause()
            }

            WorkoutActiveAction.RequestFinish -> handleRequestFinish()

            WorkoutActiveAction.DismissShortWorkoutDialog -> {
                localState.update { it.copy(showShortWorkoutDialog = false) }
            }

            WorkoutActiveAction.ConfirmDiscardWorkout -> handleDiscardWorkout()

            is WorkoutActiveAction.ToggleExerciseExpanded -> {
                localState.update { state ->
                    val updated = if (action.key in state.collapsedExerciseKeys) {
                        state.collapsedExerciseKeys - action.key
                    } else {
                        state.collapsedExerciseKeys + action.key
                    }
                    state.copy(collapsedExerciseKeys = updated)
                }
            }

            is WorkoutActiveAction.RemoveGymExercise -> removeGymExercise(action.exerciseIndex)
            is WorkoutActiveAction.ToggleSetComplete -> toggleSetComplete(action.exerciseIndex, action.setIndex)
            is WorkoutActiveAction.UpdateSetWeight -> updateSetWeight(action.exerciseIndex, action.setIndex, action.weightKg)
            is WorkoutActiveAction.UpdateSetReps -> updateSetReps(action.exerciseIndex, action.setIndex, action.reps)
            is WorkoutActiveAction.AddSet -> addSet(action.exerciseIndex)
            is WorkoutActiveAction.RemoveSet -> removeSet(action.exerciseIndex, action.setIndex)

            WorkoutActiveAction.OpenExercisePicker -> {
                if (localState.value.muscleFilters.isEmpty()) {
                    loadCatalogFilters()
                }
                localState.update { it.copy(isPickerOpen = true) }
                refreshCatalogSearch()
            }

            WorkoutActiveAction.DismissExercisePicker -> {
                localState.update { it.copy(isPickerOpen = false) }
            }

            is WorkoutActiveAction.UpdateSearchQuery -> {
                localState.update { it.copy(searchQuery = action.query) }
                refreshCatalogSearch()
            }

            is WorkoutActiveAction.SelectMuscleFilter -> {
                localState.update { it.copy(selectedMuscleFilter = action.muscle) }
                refreshCatalogSearch()
            }

            is WorkoutActiveAction.SelectEquipmentFilter -> {
                localState.update { it.copy(selectedEquipmentFilter = action.equipment) }
                refreshCatalogSearch()
            }

            is WorkoutActiveAction.AddGymExercise -> addGymExercise(action.exercise)
        }
    }

    /**
     * Valida a duração mínima ativa antes de persistir o treino: treinos abaixo de [minWorkoutSeconds]
     * abrem o diálogo de confirmação para continuar gravando ou descartar sem pontuar.
     */
    private fun handleRequestFinish() {
        val current = workoutSessionManager.session.value ?: return
        if (localState.value.isFinishing) return

        if (current.activeDurationSec < minWorkoutSeconds) {
            localState.update { it.copy(showShortWorkoutDialog = true) }
            return
        }

        localState.update { it.copy(isFinishing = true) }
        viewModelScope.launch {
            val result = workoutSessionManager.finishSession()
            result.fold(
                onSuccess = { workoutId ->
                    localState.update { it.copy(isFinishing = false) }
                    _effects.send(WorkoutActiveEffect.Finished(workoutId))
                },
                onFailure = { error ->
                    localState.update { it.copy(isFinishing = false) }
                    _effects.send(
                        WorkoutActiveEffect.ShowMessage(
                            error.message ?: "Não foi possível finalizar o treino."
                        )
                    )
                }
            )
        }
    }

    private fun handleDiscardWorkout() {
        localState.update { it.copy(showShortWorkoutDialog = false, isFinishing = true) }
        viewModelScope.launch {
            workoutSessionManager.discardSession()
            localState.update { it.copy(isFinishing = false) }
            _effects.send(WorkoutActiveEffect.Discarded)
        }
    }

    /**
     * Adiciona um exercício do catálogo à sessão atual pré-preenchendo carga e repetições
     * com base no último registro histórico do usuário (fallback: 1 série 0 kg × 10 reps).
     */
    private fun addGymExercise(exercise: CatalogExercise) {
        localState.update { it.copy(isPickerOpen = false) }
        viewModelScope.launch {
            val previousSets = runCatching {
                workoutRepository.getPreviousSetsByExerciseId()[exercise.id].orEmpty()
            }.getOrDefault(emptyList())

            val initialSets = if (previousSets.isNotEmpty()) {
                previousSets.mapIndexed { index, prev ->
                    GymSetEntry(
                        setNumber = index + 1,
                        weightKg = prev.weightKg,
                        reps = prev.reps,
                        isCompleted = false,
                        previousWeightKg = prev.weightKg,
                        previousReps = prev.reps
                    )
                }
            } else {
                listOf(
                    GymSetEntry(
                        setNumber = 1,
                        weightKg = 0.0,
                        reps = 10,
                        isCompleted = false
                    )
                )
            }

            val currentExercises = workoutSessionManager.session.value?.gymExercises.orEmpty()
            val newExercise = CompletedGymExercise(
                exerciseId = exercise.id,
                name = exercise.name,
                primaryMuscle = exercise.primaryMuscles.firstOrNull() ?: "geral",
                equipment = exercise.equipment,
                imageUrl = exercise.imageUrls.firstOrNull(),
                sets = initialSets
            )
            workoutSessionManager.updateGymExercises(currentExercises + newExercise)
        }
    }

    private fun removeGymExercise(exerciseIndex: Int) {
        val current = workoutSessionManager.session.value?.gymExercises.orEmpty()
        if (exerciseIndex !in current.indices) return
        val updated = current.toMutableList().apply { removeAt(exerciseIndex) }
        workoutSessionManager.updateGymExercises(updated)
    }

    private fun toggleSetComplete(exerciseIndex: Int, setIndex: Int) {
        updateSet(exerciseIndex, setIndex) { set ->
            set.copy(isCompleted = !set.isCompleted)
        }
    }

    private fun updateSetWeight(exerciseIndex: Int, setIndex: Int, weightKg: Double) {
        updateSet(exerciseIndex, setIndex) { set ->
            set.copy(weightKg = weightKg.coerceAtLeast(0.0))
        }
    }

    private fun updateSetReps(exerciseIndex: Int, setIndex: Int, reps: Int) {
        updateSet(exerciseIndex, setIndex) { set ->
            set.copy(reps = reps.coerceAtLeast(0))
        }
    }

    private fun addSet(exerciseIndex: Int) {
        updateExercise(exerciseIndex) { exercise ->
            val previous = exercise.sets.lastOrNull()
            val newSet = GymSetEntry(
                setNumber = exercise.sets.size + 1,
                weightKg = previous?.weightKg ?: 0.0,
                reps = previous?.reps ?: 10,
                isCompleted = false,
                previousWeightKg = previous?.previousWeightKg,
                previousReps = previous?.previousReps
            )
            exercise.copy(sets = exercise.sets + newSet)
        }
    }

    /** Remove a série e renumera `setNumber` sequencialmente (1..N) para manter consistência visual. */
    private fun removeSet(exerciseIndex: Int, setIndex: Int) {
        updateExercise(exerciseIndex) { exercise ->
            if (setIndex !in exercise.sets.indices) {
                exercise
            } else {
                val remaining = exercise.sets.toMutableList().apply { removeAt(setIndex) }
                val renumbered = remaining.mapIndexed { idx, set ->
                    set.copy(setNumber = idx + 1)
                }
                exercise.copy(sets = renumbered)
            }
        }
    }

    private inline fun updateSet(
        exerciseIndex: Int,
        setIndex: Int,
        transform: (GymSetEntry) -> GymSetEntry
    ) {
        updateExercise(exerciseIndex) { exercise ->
            if (setIndex !in exercise.sets.indices) {
                exercise
            } else {
                val updatedSets = exercise.sets.toMutableList()
                updatedSets[setIndex] = transform(updatedSets[setIndex])
                exercise.copy(sets = updatedSets)
            }
        }
    }

    private inline fun updateExercise(
        exerciseIndex: Int,
        transform: (CompletedGymExercise) -> CompletedGymExercise
    ) {
        val current = workoutSessionManager.session.value?.gymExercises.orEmpty()
        if (exerciseIndex !in current.indices) return
        val updated = current.toMutableList()
        updated[exerciseIndex] = transform(updated[exerciseIndex])
        workoutSessionManager.updateGymExercises(updated)
    }

    private fun loadCatalogFilters() {
        viewModelScope.launch {
            val muscles = exerciseCatalogRepository.getMuscleFilters()
            val equipments = exerciseCatalogRepository.getEquipmentFilters()
            localState.update {
                it.copy(
                    muscleFilters = muscles,
                    equipmentFilters = equipments
                )
            }
        }
    }

    /** Cancela a busca anterior no catálogo para evitar race condition com respostas fora de ordem. */
    private fun refreshCatalogSearch() {
        catalogSearchJob?.cancel()
        catalogSearchJob = viewModelScope.launch {
            val snapshot = localState.value
            localState.update { it.copy(isCatalogLoading = true) }
            val results = exerciseCatalogRepository.searchExercises(
                query = snapshot.searchQuery,
                muscleFilter = snapshot.selectedMuscleFilter,
                equipmentFilter = snapshot.selectedEquipmentFilter
            )
            localState.update {
                it.copy(
                    catalogExercises = results,
                    isCatalogLoading = false
                )
            }
        }
    }

    private fun mapToUiState(
        session: ActiveWorkoutSession?,
        local: LocalActiveState
    ): WorkoutActiveUiState {
        if (session == null) {
            return WorkoutActiveUiState(
                modality = initialModality,
                minWorkoutSeconds = minWorkoutSeconds,
                showShortWorkoutDialog = local.showShortWorkoutDialog,
                isFinishing = local.isFinishing,
                collapsedExerciseKeys = local.collapsedExerciseKeys,
                isPickerOpen = local.isPickerOpen,
                searchQuery = local.searchQuery,
                selectedMuscleFilter = local.selectedMuscleFilter,
                selectedEquipmentFilter = local.selectedEquipmentFilter,
                muscleFilters = local.muscleFilters,
                equipmentFilters = local.equipmentFilters,
                catalogExercises = local.catalogExercises,
                isCatalogLoading = local.isCatalogLoading
            )
        }

        val totalSets = session.gymExercises.sumOf { it.sets.size }
        return WorkoutActiveUiState(
            workoutId = session.workoutId,
            modality = session.modality,
            routineName = session.routineName,
            isPaused = session.isPaused,
            elapsedSeconds = session.elapsedSeconds,
            activeDurationSec = session.activeDurationSec,
            distanceMeters = session.distanceMeters,
            steps = session.steps,
            currentSpeedMps = session.currentSpeedMps,
            averagePaceSecPerKm = session.averagePaceSecPerKm,
            gpsStatus = session.gpsStatus,
            routePoints = session.routePoints,
            gymExercises = session.gymExercises,
            completedSetsCount = session.completedSetsCount,
            totalSetsCount = totalSets,
            totalVolumeKg = session.totalVolumeKg,
            estimatedCaloriesKcal = session.estimatedCaloriesKcal,
            estimatedPoints = session.estimatedPoints,
            showShortWorkoutDialog = local.showShortWorkoutDialog,
            minWorkoutSeconds = minWorkoutSeconds,
            isFinishing = local.isFinishing,
            collapsedExerciseKeys = local.collapsedExerciseKeys,
            isPickerOpen = local.isPickerOpen,
            searchQuery = local.searchQuery,
            selectedMuscleFilter = local.selectedMuscleFilter,
            selectedEquipmentFilter = local.selectedEquipmentFilter,
            muscleFilters = local.muscleFilters,
            equipmentFilters = local.equipmentFilters,
            catalogExercises = local.catalogExercises,
            isCatalogLoading = local.isCatalogLoading
        )
    }
}
