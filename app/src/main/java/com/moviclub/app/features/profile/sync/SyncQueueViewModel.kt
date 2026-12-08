package com.moviclub.app.features.profile.sync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.local.dao.WorkoutDao
import com.moviclub.app.core.data.mapper.toDomain
import com.moviclub.app.core.data.repository.UserRepository
import com.moviclub.app.core.domain.model.SyncStatus
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.sync.SyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SyncQueueViewModel @Inject constructor(
    private val workoutDao: WorkoutDao,
    private val userRepository: UserRepository,
    private val networkMonitor: NetworkMonitor,
    private val syncScheduler: SyncScheduler
) : ViewModel() {

    private val _effects = Channel<SyncQueueEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    val uiState: StateFlow<SyncQueueUiState> = combine(
        workoutDao.observePendingAndFailedWorkouts(),
        userRepository.observeUserPreferences(),
        networkMonitor.isOnline,
        syncScheduler.observeSyncRunning()
    ) { entities, prefs, isOnline, workerRunning ->
        val workouts = entities.map { it.toDomain() }
        val anyRowSyncing = workouts.any { it.syncStatus == SyncStatus.SYNCING }
        SyncQueueUiState(
            isOnline = isOnline,
            isSyncing = workerRunning || anyRowSyncing,
            items = workouts,
            lastSyncMillis = prefs.lastWorkoutSyncMillis
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SyncQueueUiState(isOnline = networkMonitor.isCurrentlyOnline())
    )

    fun onAction(action: SyncQueueAction) {
        when (action) {
            SyncQueueAction.SyncNowClicked -> triggerSyncNow()
            is SyncQueueAction.WorkoutClicked -> openWorkoutDetail(action.workoutId)
        }
    }

    private fun triggerSyncNow() {
        val state = uiState.value
        viewModelScope.launch {
            if (!networkMonitor.isCurrentlyOnline() || !state.isOnline) {
                _effects.send(
                    SyncQueueEffect.ShowMessage(
                        "Você está offline. A sincronização ocorrerá automaticamente quando houver conexão."
                    )
                )
                return@launch
            }

            if (!state.hasPendingOrFailedItems) {
                _effects.send(
                    SyncQueueEffect.ShowMessage("Todos os treinos já estão sincronizados.")
                )
                return@launch
            }

            syncScheduler.enqueueImmediateWorkoutSync(retryFailed = true)
            _effects.send(
                SyncQueueEffect.ShowMessage("Sincronização com o Firebase iniciada.")
            )
        }
    }

    private fun openWorkoutDetail(workoutId: String) {
        viewModelScope.launch {
            _effects.send(SyncQueueEffect.NavigateToWorkoutDetail(workoutId))
        }
    }
}
