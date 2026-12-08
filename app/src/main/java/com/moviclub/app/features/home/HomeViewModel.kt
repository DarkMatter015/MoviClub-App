package com.moviclub.app.features.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.local.dao.SocialCacheDao
import com.moviclub.app.core.data.local.dao.WorkoutDao
import com.moviclub.app.core.data.local.entity.CachedFriendEntity
import com.moviclub.app.core.data.local.entity.CachedRankingEntryEntity
import com.moviclub.app.core.data.local.entity.WorkoutEntity
import com.moviclub.app.core.data.local.prefs.UserPreferencesDataStore
import com.moviclub.app.core.data.mapper.toDomain
import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.util.DateTimeKeys
import com.moviclub.app.features.home.components.buildWeekTimeline
import com.moviclub.app.features.home.components.formatFirstName
import com.moviclub.app.features.home.components.formatHourMinute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(
    authRepository: AuthRepository,
    workoutDao: WorkoutDao,
    socialCacheDao: SocialCacheDao,
    preferencesDataStore: UserPreferencesDataStore,
    networkMonitor: NetworkMonitor
) : ViewModel() {

    private data class WorkoutBundle(
        val weekWorkouts: List<WorkoutEntity>,
        val completedWorkouts: List<WorkoutEntity>,
        val pendingCount: Int
    )

    private data class SocialBundle(
        val friends: List<CachedFriendEntity>,
        val leagueRanking: List<CachedRankingEntryEntity>,
        val isOnline: Boolean,
        val lastSocialSyncMillis: Long
    )

    private val effects = Channel<HomeEffect>(Channel.BUFFERED)
    val effect: Flow<HomeEffect> = effects.receiveAsFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<HomeUiState> = authRepository.observeCurrentUserProfile()
        .flatMapLatest { profile ->
            if (profile == null) {
                flowOf(HomeUiState(isOffline = !networkMonitor.isCurrentlyOnline()))
            } else {
                val weekKey = DateTimeKeys.currentWeekKey()
                val monthKey = DateTimeKeys.currentMonthKey()
                val leagueScopeKey = "LEAGUE_${profile.currentLeague.name}:$monthKey"

                val workoutFlow = combine(
                    workoutDao.observeWorkoutsByWeek(profile.uid, weekKey),
                    workoutDao.observeCompletedWorkouts(profile.uid),
                    authRepository.observePendingSyncCount()
                ) { weekWorkouts, completedWorkouts, pendingCount ->
                    WorkoutBundle(weekWorkouts, completedWorkouts, pendingCount)
                }

                val socialFlow = combine(
                    socialCacheDao.observeFriends(),
                    socialCacheDao.observeRanking(leagueScopeKey),
                    networkMonitor.isOnline,
                    preferencesDataStore.lastSocialSyncMillis
                ) { friends, ranking, isOnline, lastSyncMillis ->
                    SocialBundle(friends, ranking, isOnline, lastSyncMillis)
                }

                combine(workoutFlow, socialFlow) { workoutData, socialData ->
                    val zoneId = ZoneId.systemDefault()
                    val today = LocalDate.now(zoneId)
                    val todayKey = DateTimeKeys.todayLocalDateKey(zoneId)

                    val domainWeekWorkouts = workoutData.weekWorkouts.map { it.toDomain() }
                    val todayWorkouts = domainWeekWorkouts.filter { workout ->
                        Instant.ofEpochMilli(workout.startedAt).atZone(zoneId).toLocalDate() == today
                    }

                    val weeklyProgress = when (profile.weeklyGoalType) {
                        WeeklyGoalType.WORKOUTS_COUNT -> domainWeekWorkouts.size
                        WeeklyGoalType.POINTS -> domainWeekWorkouts.sumOf { it.points }
                    }

                    val myEntry = socialData.leagueRanking.firstOrNull { it.uid == profile.uid }
                    val entryAbove = myEntry?.let { current ->
                        socialData.leagueRanking.firstOrNull { it.position == current.position - 1 }
                    }
                    val pointsToNext = if (myEntry != null && entryAbove != null) {
                        (entryAbove.points - myEntry.points + 1).coerceAtLeast(1)
                    } else {
                        null
                    }

                    val friendsToday = socialData.friends
                        .filter { it.lastWorkoutDate == todayKey }
                        .map { friend ->
                            ActiveFriendSummary(
                                uid = friend.friendUid,
                                displayName = friend.displayName,
                                photoUrl = friend.photoUrl
                            )
                        }

                    HomeUiState(
                        firstName = formatFirstName(profile.displayName),
                        effectiveStreak = DateTimeKeys.effectiveStreak(
                            currentStreak = profile.currentStreak,
                            lastWorkoutDate = profile.lastWorkoutDate,
                            zoneId = zoneId
                        ),
                        trainedToday = profile.lastWorkoutDate == todayKey || todayWorkouts.isNotEmpty(),
                        pendingSyncCount = workoutData.pendingCount,
                        pointsToday = todayWorkouts.sumOf { it.points },
                        activeMinutesToday = todayWorkouts.sumOf { it.activeDurationSec } / 60L,
                        weeklyGoalType = profile.weeklyGoalType,
                        weeklyGoalTarget = profile.weeklyGoalTarget,
                        weeklyCurrentProgress = weeklyProgress,
                        weekDays = buildWeekTimeline(domainWeekWorkouts, today, zoneId),
                        ranking = RankingSnapshotUi(
                            league = profile.currentLeague,
                            currentMonthPoints = profile.currentMonthPoints,
                            position = myEntry?.position,
                            pointsToNextPosition = pointsToNext
                        ),
                        friendsTrainedToday = friendsToday,
                        lastWorkout = workoutData.completedWorkouts.firstOrNull()?.toDomain(),
                        isOffline = !socialData.isOnline,
                        cachedAtTimeLabel = formatHourMinute(socialData.lastSocialSyncMillis, zoneId)
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState()
        )

    fun onAction(action: HomeAction) {
        when (action) {
            HomeAction.OpenSyncQueue -> sendEffect(HomeEffect.NavigateToSyncQueue)
            HomeAction.OpenTraining -> sendEffect(HomeEffect.NavigateToTraining)
            is HomeAction.QuickStartWorkout -> sendEffect(HomeEffect.StartWorkout(action.modality))
            HomeAction.OpenRanking -> sendEffect(HomeEffect.NavigateToSocialRankings)
            HomeAction.OpenFriends -> sendEffect(HomeEffect.NavigateToSocialFriends)
            is HomeAction.OpenWorkoutDetail -> sendEffect(HomeEffect.NavigateToWorkoutDetail(action.workoutId))
        }
    }

    private fun sendEffect(effect: HomeEffect) {
        viewModelScope.launch { effects.send(effect) }
    }
}