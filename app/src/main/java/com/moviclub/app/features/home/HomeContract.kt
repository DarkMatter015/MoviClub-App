package com.moviclub.app.features.home

import androidx.compose.runtime.Immutable
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.domain.model.Workout
import java.time.LocalDate

/**
 * Estado consolidado exibido no ícone de nuvem da barra superior e no diálogo de sincronização.
 */
enum class HomeSyncDisplayStatus {
    SYNCED,
    SYNCING,
    OFFLINE,
    PENDING,
    ERROR
}

@Immutable
data class WeekDayStatus(
    val shortLabel: String,
    val hasWorkout: Boolean,
    val isToday: Boolean
)

@Immutable
data class ActiveFriendSummary(
    val uid: String,
    val displayName: String,
    val photoUrl: String? = null
)

@Immutable
data class RankingSnapshotUi(
    val league: League = League.BRONZE,
    val currentMonthPoints: Int = 0,
    val position: Int? = null,
    val pointsToNextPosition: Int? = null
)

@Immutable
data class HomeUiState(
    val firstName: String = "Atleta",
    val effectiveStreak: Int = 0,
    val trainedToday: Boolean = false,
    val pendingSyncCount: Int = 0,
    val pointsToday: Int = 0,
    val activeMinutesToday: Long = 0L,
    val weeklyGoalType: WeeklyGoalType = WeeklyGoalType.WORKOUTS_COUNT,
    val weeklyGoalTarget: Int = GameRules.DEFAULT_WEEKLY_WORKOUTS_TARGET,
    val weeklyCurrentProgress: Int = 0,
    val weekDays: List<WeekDayStatus> = defaultWeekDays(),
    val ranking: RankingSnapshotUi = RankingSnapshotUi(),
    val friendsTrainedToday: List<ActiveFriendSummary> = emptyList(),
    val lastWorkout: Workout? = null,
    val isOffline: Boolean = false,
    val cachedAtTimeLabel: String? = null,
    val syncStatus: HomeSyncDisplayStatus = HomeSyncDisplayStatus.SYNCED,
    val failedSyncCount: Int = 0,
    val isSyncing: Boolean = false,
    val syncErrorMessage: String? = null,
    val lastWorkoutSyncLabel: String? = null,
    val showSyncStatusModal: Boolean = false
) {
    val weeklyProgressFraction: Float
        get() = if (weeklyGoalTarget <= 0) {
            0f
        } else {
            (weeklyCurrentProgress.toFloat() / weeklyGoalTarget).coerceIn(0f, 1f)
        }

    val isWeeklyGoalCompleted: Boolean
        get() = weeklyGoalTarget > 0 && weeklyCurrentProgress >= weeklyGoalTarget
}

/**
 * Gera a lista padrão de 7 dias da semana (segunda a domingo) usada no estado inicial antes do Room emitir.
 */
fun defaultWeekDays(
    todayIndex: Int = LocalDate.now().dayOfWeek.value - 1
): List<WeekDayStatus> {
    val labels = listOf("S", "T", "Q", "Q", "S", "S", "D")
    return labels.mapIndexed { index, label ->
        WeekDayStatus(
            shortLabel = label,
            hasWorkout = false,
            isToday = index == todayIndex
        )
    }
}

sealed interface HomeAction {
    data object OpenSyncStatusModal : HomeAction
    data object DismissSyncStatusModal : HomeAction
    data object RetrySyncClicked : HomeAction
    data object OpenTraining : HomeAction
    data class QuickStartWorkout(val modality: Modality) : HomeAction
    data object OpenRanking : HomeAction
    data object OpenFriends : HomeAction
    data class OpenWorkoutDetail(val workoutId: String) : HomeAction
}

sealed interface HomeEffect {
    data object NavigateToTraining : HomeEffect
    data class StartWorkout(val modality: Modality) : HomeEffect
    data object NavigateToSocialRankings : HomeEffect
    data object NavigateToSocialFriends : HomeEffect
    data class NavigateToWorkoutDetail(val workoutId: String) : HomeEffect
}