package com.moviclub.app.features.profile.sync

import androidx.compose.runtime.Immutable
import com.moviclub.app.core.domain.model.SyncStatus
import com.moviclub.app.core.domain.model.Workout

@Immutable
data class SyncQueueUiState(
    val isOnline: Boolean = true,
    val isSyncing: Boolean = false,
    val items: List<Workout> = emptyList(),
    val lastSyncMillis: Long = 0L
) {
    val hasPendingOrFailedItems: Boolean
        get() = items.any { it.syncStatus != SyncStatus.SYNCED }

    val canSyncNow: Boolean
        get() = isOnline && !isSyncing && hasPendingOrFailedItems
}

sealed interface SyncQueueAction {
    data object SyncNowClicked : SyncQueueAction
    data class WorkoutClicked(val workoutId: String) : SyncQueueAction
}

sealed interface SyncQueueEffect {
    data class NavigateToWorkoutDetail(val workoutId: String) : SyncQueueEffect
    data class ShowMessage(val message: String) : SyncQueueEffect
}
