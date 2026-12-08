package com.moviclub.app.features.profile.sensors

import com.moviclub.app.core.data.repository.UserRepository
import com.moviclub.app.core.domain.model.SensorSensitivity
import com.moviclub.app.core.domain.model.UserPreferences
import com.moviclub.app.core.domain.model.UserProfile
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.hardware.sensor.AccelerometerReading
import com.moviclub.app.core.hardware.sensor.AccelerometerSource
import com.moviclub.app.core.hardware.sensor.AccelerometerTracker
import com.moviclub.app.core.hardware.sensor.GpsSignalStatus
import com.moviclub.app.core.hardware.sensor.LocationReading
import com.moviclub.app.core.hardware.sensor.LocationTracker
import com.moviclub.app.core.hardware.sensor.StepCounterTracker
import com.moviclub.app.core.hardware.sensor.StepDetectorSource
import com.moviclub.app.core.hardware.sensor.StepEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SensorDiagnosticsViewModelTest {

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
    fun reflectsLiveAccelerometerStepCounterResetLocationAndSensitivity() = runTest(testDispatcher) {
        val accelTracker = FakeAccelerometerTracker()
        val stepTracker = FakeStepCounterTracker()
        val locationTracker = FakeLocationTracker()
        val userRepo = FakeUserRepository()

        val viewModel = SensorDiagnosticsViewModel(
            accelerometerTracker = accelTracker,
            stepCounterTracker = stepTracker,
            locationTracker = locationTracker,
            userRepository = userRepo
        )
        val collectJob = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()

        accelTracker.readings.value = AccelerometerReading(
            x = 0.5f,
            y = 1.2f,
            z = -0.3f,
            magnitude = 1.33f,
            source = AccelerometerSource.LINEAR_ACCELERATION,
            sensorName = "Test Linear Accel"
        )
        viewModel.onAction(
            SensorDiagnosticsAction.PermissionsUpdated(
                hasActivityRecognition = true,
                hasLocation = true
            )
        )
        advanceUntilIdle()

        stepTracker.stepEvents.emit(StepEvent(StepDetectorSource.HARDWARE_STEP_DETECTOR))
        stepTracker.stepEvents.emit(StepEvent(StepDetectorSource.HARDWARE_STEP_DETECTOR))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(AccelerometerSource.LINEAR_ACCELERATION, state.accelSource)
        assertEquals(1.33f, state.accelMagnitude, 0.001f)
        assertEquals(2, state.testStepCount)
        assertEquals(GpsSignalStatus.LOCKED_PRECISE, state.gpsStatus)
        assertEquals(-23.5505, state.latitude ?: 0.0, 0.0001)

        viewModel.onAction(SensorDiagnosticsAction.ResetStepTestClicked)
        viewModel.onAction(SensorDiagnosticsAction.SensitivitySelected(SensorSensitivity.HIGH))
        advanceUntilIdle()

        assertEquals(0, viewModel.uiState.value.testStepCount)
        assertEquals(SensorSensitivity.HIGH, viewModel.uiState.value.sensitivity)
        collectJob.cancel()
    }

    private class FakeAccelerometerTracker : AccelerometerTracker {
        val readings = MutableStateFlow(
            AccelerometerReading(source = AccelerometerSource.LINEAR_ACCELERATION)
        )

        override fun activeSource(): AccelerometerSource = AccelerometerSource.LINEAR_ACCELERATION
        override fun observeReadings(): Flow<AccelerometerReading> = readings
    }

    private class FakeStepCounterTracker : StepCounterTracker {
        val stepEvents = MutableSharedFlow<StepEvent>()

        override fun activeSource(hasActivityRecognitionPermission: Boolean): StepDetectorSource =
            if (hasActivityRecognitionPermission) {
                StepDetectorSource.HARDWARE_STEP_DETECTOR
            } else {
                StepDetectorSource.ACCELEROMETER_PEAK_FALLBACK
            }

        override fun observeSteps(
            sensitivity: Flow<SensorSensitivity>,
            hasActivityRecognitionPermission: Boolean
        ): Flow<StepEvent> = stepEvents
    }

    private class FakeLocationTracker : LocationTracker {
        override fun isLocationProviderEnabled(): Boolean = true
        override fun observeLocation(hasLocationPermission: Boolean): Flow<LocationReading> =
            if (!hasLocationPermission) {
                flowOf(LocationReading(status = GpsSignalStatus.PERMISSION_DENIED))
            } else {
                flowOf(
                    LocationReading(
                        latitude = -23.5505,
                        longitude = -46.6333,
                        accuracyMeters = 9.0f,
                        status = GpsSignalStatus.LOCKED_PRECISE
                    )
                )
            }
    }

    private class FakeUserRepository : UserRepository {
        private val prefs = MutableStateFlow(UserPreferences())

        override fun observeCurrentUserProfile(): Flow<UserProfile?> = flowOf(null)
        override fun observeUserPreferences(): Flow<UserPreferences> = prefs
        override suspend fun updateDisplayName(displayName: String): Result<UserProfile> =
            Result.failure(IllegalStateException("Unused"))
        override suspend fun updateWeeklyGoal(goalType: WeeklyGoalType, target: Int): Result<UserProfile> =
            Result.failure(IllegalStateException("Unused"))
        override suspend fun updateGlobalRankingVisibility(isPublic: Boolean): Result<Boolean> = Result.success(isPublic)
        override suspend fun recalculateProfileScore(): Result<Int> = Result.success(0)
        override suspend fun setSensorSensitivity(sensitivity: SensorSensitivity) {
            prefs.value = prefs.value.copy(sensorSensitivity = sensitivity)
        }
        override suspend fun setKeepScreenOn(enabled: Boolean) {}
        override suspend fun setWorkoutFeedbackHaptics(enabled: Boolean) {}
        override suspend fun setNotifyStreakReminder(enabled: Boolean) {}
        override suspend fun setStreakReminderTime(hour: Int, minute: Int) {}
        override suspend fun setNotifyRankingAlerts(enabled: Boolean) {}
    }
}
