package com.moviclub.app.features.profile.sync

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.SyncStatus
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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

class SyncQueueViewModel(
    initialState: SyncQueueUiState = SyncQueueUiState()
) : ViewModel() {

    private val _uiState = MutableStateFlow(initialState)
    val uiState: StateFlow<SyncQueueUiState> = _uiState.asStateFlow()

    private val effects = Channel<SyncQueueEffect>(Channel.BUFFERED)
    val effect: Flow<SyncQueueEffect> = effects.receiveAsFlow()

    fun onAction(action: SyncQueueAction) {
        when (action) {
            SyncQueueAction.SyncNow -> {
                if (!_uiState.value.isOnline || _uiState.value.isSyncing) return
                // TODO: disparar SyncWorkoutWorker imediato no WorkManager quando Room/Firebase estiverem ativos.
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        lastSyncLabel = "Verificado agora"
                    )
                }
            }

            SyncQueueAction.Back -> {
                viewModelScope.launch { effects.send(SyncQueueEffect.NavigateBack) }
            }
        }
    }
}
