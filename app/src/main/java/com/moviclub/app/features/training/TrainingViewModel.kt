package com.moviclub.app.features.training

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.domain.calculator.LevelCalculator
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.Workout
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel da aba Treinos.
 *
 * [workouts] é o fluxo de treinos do usuário. Enquanto o `WorkoutRepository` (Room) não existe,
 * o padrão é uma lista vazia; quando o repositório for criado, injete `workoutRepository.observeWorkouts()`.
 */
class TrainingViewModel(
    workouts: Flow<List<Workout>> = flowOf(emptyList()),
    private val zoneId: ZoneId = ZoneId.systemDefault(),
    private val today: () -> LocalDate = { LocalDate.now(zoneId) }
) : ViewModel() {

    private val selectedModality = MutableStateFlow(Modality.WALKING)
    private val statsPeriod = MutableStateFlow(StatsPeriod.WEEK)
    private val historyFilter = MutableStateFlow(HistoryFilter.ALL)

    private val effects = Channel<TrainingEffect>(Channel.BUFFERED)
    val effect: Flow<TrainingEffect> = effects.receiveAsFlow()

    val uiState: StateFlow<TrainingUiState> = combine(
        workouts,
        selectedModality,
        statsPeriod,
        historyFilter
    ) { allWorkouts, modality, period, filter ->
        buildState(allWorkouts, modality, period, filter)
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
            TrainingAction.StartWorkout -> sendEffect(TrainingEffect.StartWorkout(selectedModality.value))
            TrainingAction.OpenSensorDiagnostics -> sendEffect(TrainingEffect.NavigateToSensorDiagnostics)
            is TrainingAction.OpenWorkout -> sendEffect(TrainingEffect.NavigateToWorkoutDetail(action.workoutId))
        }
    }

    private fun sendEffect(effect: TrainingEffect) {
        viewModelScope.launch { effects.send(effect) }
    }

    private fun buildState(
        allWorkouts: List<Workout>,
        modality: Modality,
        period: StatsPeriod,
        filter: HistoryFilter
    ): TrainingUiState {
        val periodStart = periodStartMillis(period)
        val periodWorkouts = allWorkouts.filter { periodStart == null || it.startedAt >= periodStart }

        return TrainingUiState(
            modalities = Modality.entries.map { LevelCalculator.progressFor(it, allWorkouts) },
            selectedModality = modality,
            statsPeriod = period,
            stats = TrainingStats(
                workouts = periodWorkouts.size,
                points = periodWorkouts.sumOf { it.points },
                activeMinutes = periodWorkouts.sumOf { it.durationSeconds } / 60L
            ),
            historyFilter = filter,
            history = allWorkouts
                .filter { filter.modality == null || it.modality == filter.modality }
                .sortedByDescending { it.startedAt },
            hasNoWorkouts = allWorkouts.isEmpty()
        )
    }

    /** Início (epoch millis) do período selecionado; `null` = sem limite (Total). */
    private fun periodStartMillis(period: StatsPeriod): Long? {
        val date = today()
        val start = when (period) {
            StatsPeriod.WEEK -> date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            StatsPeriod.MONTH -> date.withDayOfMonth(1)
            StatsPeriod.TOTAL -> return null
        }
        return start.atStartOfDay(zoneId).toInstant().toEpochMilli()
    }
}
