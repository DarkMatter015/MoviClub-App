package com.moviclub.app.core.hardware.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.SensorSensitivity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.transform

enum class StepDetectorSource {
    HARDWARE_STEP_DETECTOR,
    ACCELEROMETER_PEAK_FALLBACK,
    UNAVAILABLE
}

data class StepEvent(
    val source: StepDetectorSource,
    val timestampMillis: Long = System.currentTimeMillis()
)

interface StepCounterTracker {
    fun activeSource(hasActivityRecognitionPermission: Boolean): StepDetectorSource
    fun observeSteps(
        sensitivity: Flow<SensorSensitivity>,
        hasActivityRecognitionPermission: Boolean
    ): Flow<StepEvent>
}

@Singleton
class AndroidStepCounterTracker @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val accelerometerTracker: AccelerometerTracker
) : StepCounterTracker {

    private val sensorManager: SensorManager?
        get() = context.getSystemService(SensorManager::class.java)

    override fun activeSource(hasActivityRecognitionPermission: Boolean): StepDetectorSource {
        val manager = sensorManager
        val hasHardwareDetector = manager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) != null
        return when {
            hasHardwareDetector && hasActivityRecognitionPermission ->
                StepDetectorSource.HARDWARE_STEP_DETECTOR
            accelerometerTracker.activeSource() != AccelerometerSource.UNAVAILABLE ->
                StepDetectorSource.ACCELEROMETER_PEAK_FALLBACK
            else -> StepDetectorSource.UNAVAILABLE
        }
    }

    override fun observeSteps(
        sensitivity: Flow<SensorSensitivity>,
        hasActivityRecognitionPermission: Boolean
    ): Flow<StepEvent> {
        return when (activeSource(hasActivityRecognitionPermission)) {
            StepDetectorSource.HARDWARE_STEP_DETECTOR -> observeHardwareStepDetector()
            StepDetectorSource.ACCELEROMETER_PEAK_FALLBACK -> observeFallbackPeakSteps(sensitivity)
            StepDetectorSource.UNAVAILABLE -> emptyFlow()
        }
    }

    private fun observeHardwareStepDetector(): Flow<StepEvent> = callbackFlow {
        val manager = sensorManager
        val stepSensor = manager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        if (manager == null || stepSensor == null) {
            close()
            return@callbackFlow
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                trySend(
                    StepEvent(
                        source = StepDetectorSource.HARDWARE_STEP_DETECTOR,
                        timestampMillis = System.currentTimeMillis()
                    )
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        manager.registerListener(listener, stepSensor, SensorManager.SENSOR_DELAY_UI)
        awaitClose {
            manager.unregisterListener(listener)
        }
    }

    private fun observeFallbackPeakSteps(sensitivity: Flow<SensorSensitivity>): Flow<StepEvent> {
        var lastPeakMillis = 0L
        var peakArmed = true
        return combine(
            accelerometerTracker.observeReadings(),
            sensitivity
        ) { reading, currentSensitivity ->
            reading.magnitude to currentSensitivity.stepThreshold
        }.transform { (magnitude, threshold) ->
            val valleyThreshold = threshold * GameRules.STEP_FALLBACK_HYSTERESIS_RATIO
            if (!peakArmed && magnitude <= valleyThreshold) {
                peakArmed = true
            }
            val now = System.currentTimeMillis()
            if (peakArmed &&
                magnitude >= threshold &&
                (now - lastPeakMillis) >= GameRules.STEP_FALLBACK_MIN_INTERVAL_MS
            ) {
                peakArmed = false
                lastPeakMillis = now
                emit(
                    StepEvent(
                        source = StepDetectorSource.ACCELEROMETER_PEAK_FALLBACK,
                        timestampMillis = now
                    )
                )
            }
        }
    }
}
