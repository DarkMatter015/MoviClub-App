package com.moviclub.app.features.training

import androidx.compose.runtime.Immutable
import com.moviclub.app.core.domain.model.GymRoutine
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.ModalityProgress
import com.moviclub.app.core.domain.model.Workout

/** Período de agregação exibido nos cards de estatísticas da aba Treinos. */
enum class StatsPeriod(val label: String) {
    WEEK("Semana"),
    MONTH("Mês"),
    TOTAL("Total")
}

/** Filtro do histórico: `null` em [modality] representa "Todos". */
enum class HistoryFilter(val label: String, val modality: Modality?) {
    ALL("Todos", null),
    WALKING("Caminhada", Modality.WALKING),
    RUNNING("Corrida", Modality.RUNNING),
    GYM("Academia", Modality.GYM)
}

@Immutable
data class TrainingStats(
    val workouts: Int = 0,
    val points: Int = 0,
    val activeMinutes: Long = 0L
)

/** Estado imutável da tela principal de Treinos (modalidades, fichas, resumo e histórico). */
@Immutable
data class TrainingUiState(
    val modalities: List<ModalityProgress> = emptyList(),
    val selectedModality: Modality = Modality.WALKING,
    val gymRoutines: List<GymRoutine> = emptyList(),
    val routineToDelete: GymRoutine? = null,
    val statsPeriod: StatsPeriod = StatsPeriod.WEEK,
    val stats: TrainingStats = TrainingStats(),
    val historyFilter: HistoryFilter = HistoryFilter.ALL,
    /** Histórico já filtrado e ordenado do mais recente ao mais antigo. */
    val history: List<Workout> = emptyList(),
    /** `true` quando o usuário ainda não registrou nenhum treino (em nenhuma modalidade). */
    val hasNoWorkouts: Boolean = true
)

/** Ações disparadas pela UI para seleção de filtros, fichas e navegação. */
sealed interface TrainingAction {
    data class SelectModality(val modality: Modality) : TrainingAction
    data class SelectStatsPeriod(val period: StatsPeriod) : TrainingAction
    data class SelectHistoryFilter(val filter: HistoryFilter) : TrainingAction
    data object StartWorkout : TrainingAction
    data object OpenSensorDiagnostics : TrainingAction
    data class OpenWorkout(val workoutId: String) : TrainingAction
    data object CreateGymRoutine : TrainingAction
    data class EditGymRoutine(val routineId: String) : TrainingAction
    data class StartGymRoutine(val routineId: String) : TrainingAction
    data class RequestDeleteGymRoutine(val routine: GymRoutine) : TrainingAction
    data object ConfirmDeleteGymRoutine : TrainingAction
    data object DismissDeleteGymRoutine : TrainingAction
}

/** Efeitos de navegação e solicitação de início de treino consumidos uma única vez pela rota. */
sealed interface TrainingEffect {
    data class StartWorkout(val modality: Modality, val routineId: String? = null) : TrainingEffect
    data object NavigateToSensorDiagnostics : TrainingEffect
    data class NavigateToWorkoutDetail(val workoutId: String) : TrainingEffect
    data class NavigateToGymRoutineEditor(val routineId: String?) : TrainingEffect
}
