package com.moviclub.app.core.hardware.sensor

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.moviclub.app.core.domain.model.SensorSensitivity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sqrt
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class SensorDiagnosticsSnapshot(
    val accelerometerSource: String = "Indisponível",
    val accelerometerAvailable: Boolean = false,
    val accelX: Float = 0f,
    val accelY: Float = 0f,
    val accelZ: Float = 0f,
    val magnitude: Float = 0f,
    val usesHardwareStepDetector: Boolean = false,
    val stepDetectorAvailable: Boolean = false,
    val detectedSteps: Int = 0,
    val hasLocationPermission: Boolean = false,
    val gpsProviderEnabled: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null
)

/**
 * Monitor leve de diagnóstico de sensores (camada `core/hardware/sensor`).
 *
 * Mantém todo acesso a `SensorManager` e `LocationManager` fora de Views e ViewModels.
 */
@Singleton
class SensorDiagnosticsMonitor @Inject constructor(
    @param:ApplicationContext private val appContext: Context
) {

    fun observe(sensitivity: SensorSensitivity): Flow<SensorDiagnosticsSnapshot> = callbackFlow {
        val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val linearAccel = sensorManager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
        val rawAccel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val activeAccel = linearAccel ?: rawAccel
        val stepSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)

        val usesLinear = linearAccel != null
        val accelSource = when {
            linearAccel != null -> "Aceleração Linear (hardware)"
            rawAccel != null -> "Acelerômetro padrão (filtro passa-alta)"
            else -> "Indisponível neste dispositivo"
        }

        val gpsState = readLocationSnapshot(appContext)
        var current = SensorDiagnosticsSnapshot(
            accelerometerSource = accelSource,
            accelerometerAvailable = activeAccel != null,
            usesHardwareStepDetector = stepSensor != null,
            stepDetectorAvailable = stepSensor != null || activeAccel != null,
            hasLocationPermission = gpsState.hasPermission,
            gpsProviderEnabled = gpsState.providerEnabled,
            latitude = gpsState.latitude,
            longitude = gpsState.longitude,
            accuracyMeters = gpsState.accuracyMeters
        )
        trySend(current)

        val gravity = FloatArray(3)
        var lastPeakTimeMs = 0L
        var lastEmitTimeMs = 0L

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val now = System.currentTimeMillis()
                when (event.sensor.type) {
                    Sensor.TYPE_LINEAR_ACCELERATION, Sensor.TYPE_ACCELEROMETER -> {
                        val x: Float
                        val y: Float
                        val z: Float
                        if (usesLinear) {
                            x = event.values[0]
                            y = event.values[1]
                            z = event.values[2]
                        } else {
                            val alpha = 0.8f
                            gravity[0] = alpha * gravity[0] + (1f - alpha) * event.values[0]
                            gravity[1] = alpha * gravity[1] + (1f - alpha) * event.values[1]
                            gravity[2] = alpha * gravity[2] + (1f - alpha) * event.values[2]
                            x = event.values[0] - gravity[0]
                            y = event.values[1] - gravity[1]
                            z = event.values[2] - gravity[2]
                        }
                        val magnitude = sqrt(x * x + y * y + z * z)
                        var steps = current.detectedSteps
                        if (stepSensor == null &&
                            magnitude >= sensitivity.stepThreshold &&
                            now - lastPeakTimeMs >= 300L
                        ) {
                            steps += 1
                            lastPeakTimeMs = now
                        }
                        current = current.copy(
                            accelX = x,
                            accelY = y,
                            accelZ = z,
                            magnitude = magnitude,
                            detectedSteps = steps
                        )
                        // Limita emissão para ~10 Hz para manter a UI leve
                        if (now - lastEmitTimeMs >= 100L) {
                            lastEmitTimeMs = now
                            trySend(current)
                        }
                    }

                    Sensor.TYPE_STEP_DETECTOR -> {
                        current = current.copy(detectedSteps = current.detectedSteps + 1)
                        trySend(current)
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        activeAccel?.let {
            sensorManager?.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
        }
        stepSensor?.let {
            sensorManager?.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
        }

        awaitClose {
            sensorManager?.unregisterListener(listener)
        }
    }

    private data class LocationSnapshot(
        val hasPermission: Boolean,
        val providerEnabled: Boolean,
        val latitude: Double?,
        val longitude: Double?,
        val accuracyMeters: Float?
    )

    private fun readLocationSnapshot(context: Context): LocationSnapshot {
        val hasFine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasPermission = hasFine || hasCoarse

        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        val gpsEnabled = runCatching {
            locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true
        }.getOrDefault(false)

        val lastLocation: Location? = if (hasPermission && locationManager != null) {
            runCatching {
                locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    ?: locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            }.getOrNull()
        } else {
            null
        }

        return LocationSnapshot(
            hasPermission = hasPermission,
            providerEnabled = gpsEnabled,
            latitude = lastLocation?.latitude,
            longitude = lastLocation?.longitude,
            accuracyMeters = lastLocation?.takeIf { it.hasAccuracy() }?.accuracy
        )
    }
}
