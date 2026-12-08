package com.moviclub.app.features.profile.sync

import com.moviclub.app.core.data.local.dao.WorkoutDao
import com.moviclub.app.core.data.local.entity.RecordingIntensitySampleEntity
import com.moviclub.app.core.data.local.entity.RecordingRoutePointEntity
import com.moviclub.app.core.data.local.entity.WorkoutEntity
import com.moviclub.app.core.data.repository.UserRepository
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.SensorSensitivity
import com.moviclub.app.core.domain.model.SyncStatus
import com.moviclub.app.core.domain.model.UserPreferences
import com.moviclub.app.core.domain.model.UserProfile
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.domain.model.WorkoutStatus
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.sync.SyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SyncQueueViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun syncNowEnqueuesImmediateSyncWithRetryFailedWhenOnlineAndHasPendingItems() =
        runTest(testDispatcher) {
            val scheduler = FakeSyncScheduler()
            val dao = FakeWorkoutDao(
                queued = listOf(
                    sampleEntity(id = "w1", syncStatus = SyncStatus.PENDING),
                    sampleEntity(id = "w2", syncStatus = SyncStatus.FAILED, error = "Timeout")
                )
            )
            val viewModel = SyncQueueViewModel(
                workoutDao = dao,
                userRepository = FakeUserRepository(lastWorkoutSyncMillis = 1_765_000_000_000L),
                networkMonitor = FakeNetworkMonitor(online = true),
                syncScheduler = scheduler
            )
            val collectJob = launch { viewModel.uiState.collect {} }
            advanceUntilIdle()

            assertEquals(2, viewModel.uiState.value.items.size)
            assertTrue(viewModel.uiState.value.canSyncNow)
            assertEquals(1_765_000_000_000L, viewModel.uiState.value.lastSyncMillis)

            viewModel.onAction(SyncQueueAction.SyncNowClicked)
            advanceUntilIdle()

            assertTrue(scheduler.immediateSyncCalled)
            assertTrue(scheduler.lastRetryFailed)
            assertEquals(
                SyncQueueEffect.ShowMessage("Sincronização com o Firebase iniciada."),
                viewModel.effects.first()
            )
            collectJob.cancel()
        }

    @Test
    fun syncNowShowsOfflineWarningWhenDisconnected() = runTest(testDispatcher) {
        val scheduler = FakeSyncScheduler()
        val viewModel = SyncQueueViewModel(
            workoutDao = FakeWorkoutDao(queued = listOf(sampleEntity("w1", SyncStatus.PENDING))),
            userRepository = FakeUserRepository(),
            networkMonitor = FakeNetworkMonitor(online = false),
            syncScheduler = scheduler
        )
        val collectJob = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.canSyncNow)

        viewModel.onAction(SyncQueueAction.SyncNowClicked)
        advanceUntilIdle()

        assertFalse(scheduler.immediateSyncCalled)
        assertEquals(
            SyncQueueEffect.ShowMessage(
                "Você está offline. A sincronização ocorrerá automaticamente quando houver conexão."
            ),
            viewModel.effects.first()
        )
        collectJob.cancel()
    }

    @Test
    fun clickingQueuedWorkoutEmitsNavigateToDetailEffect() = runTest(testDispatcher) {
        val viewModel = SyncQueueViewModel(
            workoutDao = FakeWorkoutDao(queued = listOf(sampleEntity("w-42", SyncStatus.FAILED))),
            userRepository = FakeUserRepository(),
            networkMonitor = FakeNetworkMonitor(online = true),
            syncScheduler = FakeSyncScheduler()
        )

        viewModel.onAction(SyncQueueAction.WorkoutClicked("w-42"))
        advanceUntilIdle()

        assertEquals(
            SyncQueueEffect.NavigateToWorkoutDetail("w-42"),
            viewModel.effects.first()
        )
    }

    private fun sampleEntity(
        id: String,
        syncStatus: SyncStatus,
        error: String? = null
    ) = WorkoutEntity(
        id = id,
        uid = "uid-1",
        modality = Modality.RUNNING.name,
        description = "",
        startedAt = 1_765_100_000_000L,
        endedAt = 1_765_101_800_000L,
        durationSec = 1_800L,
        activeDurationSec = 1_800L,
        distanceMeters = 5_000.0,
        steps = 6_200,
        avgIntensity = 3.0f,
        maxIntensity = 4.2f,
        intensitySamplesJson = "[]",
        routePolyline = null,
        modalityWeight = 1.6,
        points = 250,
        weeklyBonusAwarded = 0,
        monthKey = "2026-12",
        weekKey = "2026-W50",
        status = WorkoutStatus.COMPLETED.name,
        syncStatus = syncStatus.name,
        syncAttempts = if (syncStatus == SyncStatus.FAILED) 2 else 0,
        lastSyncError = error,
        syncedAt = null
    )

    private class FakeNetworkMonitor(online: Boolean) : NetworkMonitor {
        private val state = MutableStateFlow(online)
        override val isOnline: Flow<Boolean> = state
        override fun isCurrentlyOnline(): Boolean = state.value
    }

    private class FakeSyncScheduler : SyncScheduler {
        private val runningFlow = MutableStateFlow(false)
        var immediateSyncCalled = false
        var lastRetryFailed = false

        override fun enqueueWorkoutSync() {}

        override fun enqueueImmediateWorkoutSync(retryFailed: Boolean) {
            immediateSyncCalled = true
            lastRetryFailed = retryFailed
        }

        override fun observeSyncRunning(): Flow<Boolean> = runningFlow
    }

    private class FakeUserRepository(
        lastWorkoutSyncMillis: Long = 0L
    ) : UserRepository {
        private val prefs = MutableStateFlow(
            UserPreferences(lastWorkoutSyncMillis = lastWorkoutSyncMillis)
        )

        override fun observeCurrentUserProfile(): Flow<UserProfile?> = flowOf(null)
        override fun observeUserPreferences(): Flow<UserPreferences> = prefs
        override suspend fun updateDisplayName(displayName: String): Result<UserProfile> =
            Result.failure(IllegalStateException("Unused"))
        override suspend fun updateWeeklyGoal(goalType: WeeklyGoalType, target: Int): Result<UserProfile> =
            Result.failure(IllegalStateException("Unused"))
        override suspend fun updateGlobalRankingVisibility(isPublic: Boolean): Result<Boolean> = Result.success(isPublic)
        override suspend fun recalculateProfileScore(): Result<Int> = Result.success(0)
        override suspend fun setSensorSensitivity(sensitivity: SensorSensitivity) {}
        override suspend fun setKeepScreenOn(enabled: Boolean) {}
        override suspend fun setWorkoutFeedbackHaptics(enabled: Boolean) {}
        override suspend fun setNotifyStreakReminder(enabled: Boolean) {}
        override suspend fun setStreakReminderTime(hour: Int, minute: Int) {}
        override suspend fun setNotifyRankingAlerts(enabled: Boolean) {}
    }

    private class FakeWorkoutDao(
        queued: List<WorkoutEntity> = emptyList()
    ) : WorkoutDao {
        private val queuedFlow = MutableStateFlow(queued)

        override fun observeCompletedWorkouts(uid: String, modality: String?): Flow<List<WorkoutEntity>> = flowOf(emptyList())
        override fun observeWorkoutsByWeek(uid: String, weekKey: String): Flow<List<WorkoutEntity>> = flowOf(emptyList())
        override fun observeWorkoutsSince(uid: String, fromEpochMillis: Long): Flow<List<WorkoutEntity>> = flowOf(emptyList())
        override suspend fun getCompletedWorkoutsSince(uid: String, fromEpochMillis: Long): List<WorkoutEntity> = emptyList()
        override fun observeWorkoutById(id: String): Flow<WorkoutEntity?> = flowOf(null)
        override suspend fun getWorkoutById(id: String): WorkoutEntity? = null
        override fun observePendingSyncCount(): Flow<Int> = flowOf(queuedFlow.value.size)
        override suspend fun getPendingSyncCount(): Int = queuedFlow.value.size
        override fun observePendingAndFailedWorkouts(): Flow<List<WorkoutEntity>> = queuedFlow
        override suspend fun getPendingSyncWorkouts(): List<WorkoutEntity> = queuedFlow.value
        override suspend fun resetFailedWorkoutsToPending() {}
        override suspend fun getActiveOrInterruptedWorkout(uid: String): WorkoutEntity? = null
        override suspend fun upsertWorkout(entity: WorkoutEntity) {}
        override suspend fun upsertWorkouts(entities: List<WorkoutEntity>) {}
        override suspend fun updateDescriptionIfUnsynced(id: String, description: String): Int = 0
        override suspend fun deleteIfUnsynced(id: String): Int = 0
        override suspend fun updateSyncStatus(id: String, status: String, attempts: Int, error: String?, syncedAt: Long?) {}
        override suspend fun insertRoutePoint(point: RecordingRoutePointEntity) {}
        override suspend fun getRoutePoints(workoutId: String): List<RecordingRoutePointEntity> = emptyList()
        override suspend fun clearRoutePoints(workoutId: String) {}
        override suspend fun insertIntensitySample(sample: RecordingIntensitySampleEntity) {}
        override suspend fun getIntensitySamples(workoutId: String): List<RecordingIntensitySampleEntity> = emptyList()
        override suspend fun clearIntensitySamples(workoutId: String) {}
    }
}
