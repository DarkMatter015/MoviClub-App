package com.moviclub.app.features.profile.sync

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.local.dao.WorkoutDao
import com.moviclub.app.core.data.local.prefs.UserPreferencesDataStore
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.SyncStatus
import com.moviclub.app.core.sync.NetworkMonitor
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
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

private val PtBr: Locale = Locale.forLanguageTag("pt-BR")
private val SyncDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM • HH:mm", PtBr)

@Immutable
data class PendingSyncItem(
    val id: String,
    val modality: Modality,
    val dateLabel: String,
    val points: Int,
    val attempts: Int,
    val status: SyncStatus,
    val errorMessage: String? = null
)

@Immutable
data class SyncQueueUiState(
    val isOnline: Boolean = true,
    val isSyncing: Boolean = false,
    val pendingItems: List<PendingSyncItem> = emptyList(),
    val lastSyncLabel: String = "Ainda sem sincronizações registradas"
)

sealed interface SyncQueueAction {
    data object SyncNow : SyncQueueAction
    data object Back : SyncQueueAction
}

sealed interface SyncQueueEffect {
    data object NavigateBack : SyncQueueEffect
}

@HiltViewModel
class SyncQueueViewModel @Inject constructor(
    networkMonitor: NetworkMonitor,
    workoutDao: WorkoutDao,
    private val preferencesDataStore: UserPreferencesDataStore
) : ViewModel() {

    private val isSyncing = MutableStateFlow(false)

    private val effects = Channel<SyncQueueEffect>(Channel.BUFFERED)
    val effect: Flow<SyncQueueEffect> = effects.receiveAsFlow()

    val uiState: StateFlow<SyncQueueUiState> = combine(
        networkMonitor.isOnline,
        workoutDao.observePendingAndFailedWorkouts(),
        preferencesDataStore.lastWorkoutSyncMillis,
        isSyncing
    ) { online, entities, lastSyncMillis, syncing ->
        SyncQueueUiState(
            isOnline = online,
            isSyncing = syncing,
            pendingItems = entities.map { entity ->
                PendingSyncItem(
                    id = entity.id,
                    modality = Modality.fromNameOrDefault(entity.modality),
                    dateLabel = formatEpoch(entity.startedAt),
                    points = entity.points,
                    attempts = entity.syncAttempts,
                    status = SyncStatus.fromNameOrDefault(entity.syncStatus),
                    errorMessage = entity.lastSyncError
                )
            },
            lastSyncLabel = if (lastSyncMillis > 0L) {
                formatEpoch(lastSyncMillis)
            } else {
                "Ainda sem sincronizações registradas"
            }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SyncQueueUiState(isOnline = networkMonitor.isCurrentlyOnline())
    )

    fun onAction(action: SyncQueueAction) {
        when (action) {
            SyncQueueAction.SyncNow -> {
                if (!uiState.value.isOnline || isSyncing.value) return
                viewModelScope.launch {
                    isSyncing.value = true
                    // TODO: disparar SyncWorkoutWorker imediato no WorkManager quando o worker existir.
                    preferencesDataStore.setLastWorkoutSyncMillis(System.currentTimeMillis())
                    isSyncing.value = false
                }
            }

            SyncQueueAction.Back -> {
                viewModelScope.launch { effects.send(SyncQueueEffect.NavigateBack) }
            }
        }
    }

    private fun formatEpoch(epochMillis: Long): String =
        SyncDateFormatter.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))
            .replace(".", "")
}
