package com.moviclub.app.features.training

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.repository.WorkoutRepository
import com.moviclub.app.core.domain.calculator.LevelCalculator
import com.moviclub.app.core.domain.model.GymRoutine
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.Workout
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel da aba Treinos.
 *
 * Combina os fluxos reativos de treinos concluídos e fichas de academia do [WorkoutRepository]
 * com seleções locais (modalidade, período de estatísticas, filtro de histórico e confirmação
 * de exclusão) para derivar o [TrainingUiState].
 */
@HiltViewModel
class TrainingViewModel @Inject constructor(
    private val workoutRepository: WorkoutRepository
) : ViewModel() {

    private var zoneId: ZoneId = ZoneId.systemDefault()
    private var todayProvider: () -> LocalDate = { LocalDate.now(zoneId) }

    /** Construtor auxiliar para injeção determinística de fuso horário e data atual em testes unitários. */
    constructor(
        workoutRepository: WorkoutRepository,
        zoneId: ZoneId,
        today: () -> LocalDate
    ) : this(workoutRepository) {
        this.zoneId = zoneId
        this.todayProvider = today
    }

    private val selectedModality = MutableStateFlow(Modality.WALKING)
    private val statsPeriod = MutableStateFlow(StatsPeriod.WEEK)
    private val historyFilter = MutableStateFlow(HistoryFilter.ALL)
    private val routineToDelete = MutableStateFlow<GymRoutine?>(null)

    // Canal BUFFERED garante entrega única de efeitos de navegação sem perda durante trocas de configuração.
    private val effects = Channel<TrainingEffect>(Channel.BUFFERED)
    val effect: Flow<TrainingEffect> = effects.receiveAsFlow()

    private data class SelectionState(
        val modality: Modality,
        val period: StatsPeriod,
        val filter: HistoryFilter,
        val routineToDelete: GymRoutine?
    )

    private val selectionFlow = combine(
        selectedModality,
        statsPeriod,
        historyFilter,
        routineToDelete
    ) { modality, period, filter, pendingDelete ->
        SelectionState(
            modality = modality,
            period = period,
            filter = filter,
            routineToDelete = pendingDelete
        )
    }

    val uiState: StateFlow<TrainingUiState> = combine(
        workoutRepository.observeCompletedWorkouts(),
        workoutRepository.observeGymRoutines(),
        selectionFlow
    ) { allWorkouts, routines, selection ->
        buildState(
            allWorkouts = allWorkouts,
            routines = routines,
            selection = selection
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TrainingUiState(
            modalities = Modality.entries.map { LevelCalculator.progressFor(it, emptyList()) }
        )
    )

    fun onAction(action: TrainingAction) {
        when (action) {
            is TrainingAction.SelectModality -> selectedModality.value = action.modality
            is TrainingAction.SelectStatsPeriod -> statsPeriod.value = action.period
            is TrainingAction.SelectHistoryFilter -> historyFilter.value = action.filter
            TrainingAction.StartWorkout ->
                sendEffect(TrainingEffect.StartWorkout(selectedModality.value, routineId = null))
            TrainingAction.OpenSensorDiagnostics ->
                sendEffect(TrainingEffect.NavigateToSensorDiagnostics)
            is TrainingAction.OpenWorkout ->
                sendEffect(TrainingEffect.NavigateToWorkoutDetail(action.workoutId))
            TrainingAction.CreateGymRoutine ->
                sendEffect(TrainingEffect.NavigateToGymRoutineEditor(routineId = null))
            is TrainingAction.EditGymRoutine ->
                sendEffect(TrainingEffect.NavigateToGymRoutineEditor(routineId = action.routineId))
            is TrainingAction.StartGymRoutine ->
                sendEffect(TrainingEffect.StartWorkout(Modality.GYM, routineId = action.routineId))
            is TrainingAction.RequestDeleteGymRoutine ->
                routineToDelete.value = action.routine
            TrainingAction.DismissDeleteGymRoutine ->
                routineToDelete.value = null
            TrainingAction.ConfirmDeleteGymRoutine -> {
                val target = routineToDelete.value ?: return
                routineToDelete.value = null
                viewModelScope.launch {
                    workoutRepository.deleteGymRoutine(target.id)
                }
            }
        }
    }

    private fun sendEffect(effect: TrainingEffect) {
        viewModelScope.launch { effects.send(effect) }
    }

    /** Constrói o estado derivado recalculando níveis por modalidade, estatísticas do período e histórico filtrado. */
    private fun buildState(
        allWorkouts: List<Workout>,
        routines: List<GymRoutine>,
        selection: SelectionState
    ): TrainingUiState {
        val periodStart = periodStartMillis(selection.period)
        val periodWorkouts = allWorkouts.filter { periodStart == null || it.startedAt >= periodStart }

        return TrainingUiState(
            modalities = Modality.entries.map { LevelCalculator.progressFor(it, allWorkouts) },
            selectedModality = selection.modality,
            gymRoutines = routines,
            routineToDelete = selection.routineToDelete,
            statsPeriod = selection.period,
            stats = TrainingStats(
                workouts = periodWorkouts.size,
                points = periodWorkouts.sumOf { it.points },
                activeMinutes = periodWorkouts.sumOf { it.durationSeconds } / 60L
            ),
            historyFilter = selection.filter,
            history = allWorkouts
                .filter { selection.filter.modality == null || it.modality == selection.filter.modality }
                .sortedByDescending { it.startedAt },
            hasNoWorkouts = allWorkouts.isEmpty()
        )
    }

    /** Início (epoch millis) do período selecionado; `null` = sem limite (Total). */
    private fun periodStartMillis(period: StatsPeriod): Long? {
        val date = todayProvider()
        // Semana inicia na segunda-feira às 00:00 no fuso configurado; Mês inicia no dia 1.
        val start = when (period) {
            StatsPeriod.WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            StatsPeriod.MONTH -> date.withDayOfMonth(1)
            StatsPeriod.TOTAL -> return null
        }
        return start.atStartOfDay(zoneId).toInstant().toEpochMilli()
    }
}
