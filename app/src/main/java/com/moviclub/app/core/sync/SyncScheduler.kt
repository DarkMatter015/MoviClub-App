package com.moviclub.app.core.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface SyncScheduler {
    fun enqueueWorkoutSync()
    fun enqueueImmediateWorkoutSync(retryFailed: Boolean = true)
    fun observeSyncRunning(): Flow<Boolean>
}

@Singleton
class WorkManagerSyncScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) : SyncScheduler {

    private val workManager: WorkManager
        get() = WorkManager.getInstance(context)

    override fun enqueueWorkoutSync() {
        val request = buildSyncRequest(retryFailed = false)
        workManager.enqueueUniqueWork(
            UNIQUE_WORKOUT_SYNC_NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request
        )
    }

    override fun enqueueImmediateWorkoutSync(retryFailed: Boolean) {
        val request = buildSyncRequest(retryFailed = retryFailed)
        workManager.enqueueUniqueWork(
            UNIQUE_WORKOUT_SYNC_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    override fun observeSyncRunning(): Flow<Boolean> =
        workManager.getWorkInfosForUniqueWorkFlow(UNIQUE_WORKOUT_SYNC_NAME)
            .map { infos ->
                infos.any { info ->
                    info.state == WorkInfo.State.RUNNING || info.state == WorkInfo.State.ENQUEUED
                }
            }

    private fun buildSyncRequest(retryFailed: Boolean) =
        OneTimeWorkRequestBuilder<SyncWorkoutWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                INITIAL_BACKOFF_SECONDS,
                TimeUnit.SECONDS
            )
            .setInputData(
                workDataOf(SyncWorkoutWorker.KEY_RETRY_FAILED to retryFailed)
            )
            .build()

    private companion object {
        const val UNIQUE_WORKOUT_SYNC_NAME = "moviclub_sync_workouts"
        const val INITIAL_BACKOFF_SECONDS = 30L
    }
}
