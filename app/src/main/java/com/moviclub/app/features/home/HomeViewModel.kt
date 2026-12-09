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
import com.moviclub.app.core.domain.model.SyncStatus
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.sync.SyncScheduler
import com.moviclub.app.core.sync.sanitizeSyncErrorForUser
import com.moviclub.app.core.util.DateTimeKeys
import com.moviclub.app.features.home.components.buildWeekTimeline
import com.moviclub.app.features.home.components.formatFirstName
import com.moviclub.app.features.home.components.formatHourMinute
import com.moviclub.app.features.home.components.formatLastSyncLabel
import com.moviclub.app.features.home.components.resolveHomeSyncDisplayStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel reativo da tela inicial (Home).
 *
 * Agrega via `flatMapLatest` + `combine` as fontes locais e de sistema (perfil do usuário,
 * treinos da semana e fila de sync no Room, cache social de amigos/liga, DataStore de
 * timestamps, conectividade e estado ativo do WorkManager) para compor [HomeUiState] em tempo real.
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    authRepository: AuthRepository,
    workoutDao: WorkoutDao,
    socialCacheDao: SocialCacheDao,
    preferencesDataStore: UserPreferencesDataStore,
    private val networkMonitor: NetworkMonitor,
    private val syncScheduler: SyncScheduler
) : ViewModel() {

    // Agrupamentos intermediários para contornar o limite de aridade do `combine` do Kotlin Flow
    // e manter a composição legível entre domínio de treinos, cache social e controle de sync.
    private data class WorkoutBundle(
        val weekWorkouts: List<WorkoutEntity>,
        val completedWorkouts: List<WorkoutEntity>,
        val pendingAndFailedWorkouts: List<WorkoutEntity>
    )

    private data class SocialBundle(
        val friends: List<CachedFriendEntity>,
        val leagueRanking: List<CachedRankingEntryEntity>,
        val isOnline: Boolean,
        val lastSocialSyncMillis: Long,
        val lastWorkoutSyncMillis: Long
    )

    private data class SyncControlBundle(
        val isSyncRunning: Boolean,
        val showSyncStatusModal: Boolean
    )

    private val showSyncStatusModal = MutableStateFlow(false)
    private val effects = Channel<HomeEffect>(Channel.BUFFERED)
    val effect: Flow<HomeEffect> = effects.receiveAsFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<HomeUiState> = authRepository.observeCurrentUserProfile()
        .flatMapLatest { profile ->
            if (profile == null) {
                combine(networkMonitor.isOnline, showSyncStatusModal) { isOnline, showModal ->
                    HomeUiState(
                        isOffline = !isOnline,
                        syncStatus = if (isOnline) {
                            HomeSyncDisplayStatus.SYNCED
                        } else {
                            HomeSyncDisplayStatus.OFFLINE
                        },
                        showSyncStatusModal = showModal
                    )
                }
            } else {
                // Subscreve apenas a entrada da liga atual do atleta no mês corrente no cache local.
                val weekKey = DateTimeKeys.currentWeekKey()
                val monthKey = DateTimeKeys.currentMonthKey()
                val leagueScopeKey = "${monthKey}_MY_LEAGUE"

                val workoutFlow = combine(
                    workoutDao.observeWorkoutsByWeek(profile.uid, weekKey),
                    workoutDao.observeCompletedWorkouts(profile.uid),
                    workoutDao.observePendingAndFailedWorkouts()
                ) { weekWorkouts, completedWorkouts, pendingAndFailedWorkouts ->
                    WorkoutBundle(weekWorkouts, completedWorkouts, pendingAndFailedWorkouts)
                }

                val socialFlow = combine(
                    socialCacheDao.observeFriends(),
                    socialCacheDao.observeRanking(leagueScopeKey),
                    networkMonitor.isOnline,
                    preferencesDataStore.userPreferences
                ) { friends, ranking, isOnline, prefs ->
                    SocialBundle(
                        friends = friends,
                        leagueRanking = ranking,
                        isOnline = isOnline,
                        lastSocialSyncMillis = prefs.lastSocialSyncMillis,
                        lastWorkoutSyncMillis = prefs.lastWorkoutSyncMillis
                    )
                }

                val syncControlFlow = combine(
                    syncScheduler.observeSyncRunning(),
                    showSyncStatusModal
                ) { isSyncRunning, showModal ->
                    SyncControlBundle(isSyncRunning = isSyncRunning, showSyncStatusModal = showModal)
                }

                combine(workoutFlow, socialFlow, syncControlFlow) { workoutData, socialData, syncControl ->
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

                    // Calcula quantos pontos faltam para ultrapassar o competidor imediatamente acima.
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

                    // Filtra a fila global do Room pelo UID atual para evitar vazar pendências de outra conta.
                    val userQueue = workoutData.pendingAndFailedWorkouts.filter { it.uid == profile.uid }
                    val failedSyncCount = userQueue.count { it.syncStatus == SyncStatus.FAILED.name }
                    val pendingSyncCount = userQueue.size
                    val isSyncing = socialData.isOnline && (
                        syncControl.isSyncRunning ||
                            userQueue.any { it.syncStatus == SyncStatus.SYNCING.name }
                        )
                    val syncStatus = resolveHomeSyncDisplayStatus(
                        isOnline = socialData.isOnline,
                        isSyncing = isSyncing,
                        pendingCount = pendingSyncCount,
                        failedCount = failedSyncCount
                    )
                    // Prioriza a falha mais recente para exibição amigável no modal de status da nuvem.
                    val rawSyncError = (
                        userQueue.filter {
                            it.syncStatus == SyncStatus.FAILED.name && !it.lastSyncError.isNullOrBlank()
                        }.maxByOrNull { it.startedAt }
                            ?: userQueue.filter { !it.lastSyncError.isNullOrBlank() }
                                .maxByOrNull { it.startedAt }
                        )?.lastSyncError

                    HomeUiState(
                        firstName = formatFirstName(profile.displayName),
                        // Usa o `effectiveStreak` calculado em runtime para zerar visualmente a ofensiva
                        // se o último treino tiver ocorrido antes de ontem, mesmo sem sync remoto.
                        effectiveStreak = DateTimeKeys.effectiveStreak(
                            currentStreak = profile.currentStreak,
                            lastWorkoutDate = profile.lastWorkoutDate,
                            zoneId = zoneId
                        ),
                        trainedToday = profile.lastWorkoutDate == todayKey || todayWorkouts.isNotEmpty(),
                        pendingSyncCount = pendingSyncCount,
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
                        cachedAtTimeLabel = formatHourMinute(socialData.lastSocialSyncMillis, zoneId),
                        syncStatus = syncStatus,
                        failedSyncCount = failedSyncCount,
                        isSyncing = isSyncing,
                        syncErrorMessage = sanitizeSyncErrorForUser(rawSyncError),
                        lastWorkoutSyncLabel = formatLastSyncLabel(socialData.lastWorkoutSyncMillis, zoneId),
                        showSyncStatusModal = syncControl.showSyncStatusModal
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
            HomeAction.OpenSyncStatusModal -> showSyncStatusModal.value = true
            HomeAction.DismissSyncStatusModal -> showSyncStatusModal.value = false
            HomeAction.RetrySyncClicked -> {
                if (networkMonitor.isCurrentlyOnline()) {
                    syncScheduler.enqueueImmediateWorkoutSync(retryFailed = true)
                }
            }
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