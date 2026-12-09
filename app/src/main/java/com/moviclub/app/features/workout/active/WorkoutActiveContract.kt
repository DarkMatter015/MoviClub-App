package com.moviclub.app.features.workout.active

import androidx.compose.runtime.Immutable
import com.moviclub.app.core.domain.model.CatalogExercise
import com.moviclub.app.core.domain.model.CompletedGymExercise
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.hardware.sensor.GpsSignalStatus
import com.moviclub.app.core.util.LatLngPoint

/**
 * Estado unificado do treino ativo, combinando telemetria em tempo real da sessão
 * (cronômetro, GPS/passos ou exercícios/séries de academia) com estado local de UI
 * (diálogo de duração mínima, acordeão de exercícios e seletor de catálogo).
 */
@Immutable
data class WorkoutActiveUiState(
    val workoutId: String = "",
    val modality: Modality = Modality.WALKING,
    val routineName: String? = null,
    val isPaused: Boolean = false,
    val elapsedSeconds: Long = 0L,
    val activeDurationSec: Long = 0L,
    val distanceMeters: Double = 0.0,
    val steps: Int = 0,
    val currentSpeedMps: Float = 0f,
    val averagePaceSecPerKm: Int? = null,
    val gpsStatus: GpsSignalStatus = GpsSignalStatus.SEARCHING,
    val routePoints: List<LatLngPoint> = emptyList(),
    val gymExercises: List<CompletedGymExercise> = emptyList(),
    val completedSetsCount: Int = 0,
    val totalSetsCount: Int = 0,
    val totalVolumeKg: Double = 0.0,
    val estimatedCaloriesKcal: Int = 0,
    val estimatedPoints: Int = 0,
    val showShortWorkoutDialog: Boolean = false,
    val minWorkoutSeconds: Long = 300L,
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

/** Ações do usuário durante a gravação de um treino ativo (outdoor ou academia). */
sealed interface WorkoutActiveAction {
    data object Minimize : WorkoutActiveAction
    data object TogglePause : WorkoutActiveAction
    data object RequestFinish : WorkoutActiveAction
    data object DismissShortWorkoutDialog : WorkoutActiveAction
    data object ConfirmDiscardWorkout : WorkoutActiveAction

    // Gym Hevy-style actions
    data class ToggleExerciseExpanded(val key: String) : WorkoutActiveAction
    data class RemoveGymExercise(val exerciseIndex: Int) : WorkoutActiveAction
    data class ToggleSetComplete(val exerciseIndex: Int, val setIndex: Int) : WorkoutActiveAction
    data class UpdateSetWeight(val exerciseIndex: Int, val setIndex: Int, val weightKg: Double) : WorkoutActiveAction
    data class UpdateSetReps(val exerciseIndex: Int, val setIndex: Int, val reps: Int) : WorkoutActiveAction
    data class AddSet(val exerciseIndex: Int) : WorkoutActiveAction
    data class RemoveSet(val exerciseIndex: Int, val setIndex: Int) : WorkoutActiveAction

    // Mid-workout exercise picker
    data object OpenExercisePicker : WorkoutActiveAction
    data object DismissExercisePicker : WorkoutActiveAction
    data class UpdateSearchQuery(val query: String) : WorkoutActiveAction
    data class SelectMuscleFilter(val muscle: String?) : WorkoutActiveAction
    data class SelectEquipmentFilter(val equipment: String?) : WorkoutActiveAction
    data class AddGymExercise(val exercise: CatalogExercise) : WorkoutActiveAction
}

/** Efeitos únicos emitidos ao encerrar, minimizar ou descartar a sessão ativa. */
sealed interface WorkoutActiveEffect {
    data object Minimized : WorkoutActiveEffect
    data class Finished(val workoutId: String) : WorkoutActiveEffect
    data object Discarded : WorkoutActiveEffect
    data class ShowMessage(val message: String) : WorkoutActiveEffect
}
