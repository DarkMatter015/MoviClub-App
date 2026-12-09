package com.moviclub.app.core.hardware.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.moviclub.app.core.domain.GameRules
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Origem física/processada usada para obter aceleração linear sem gravidade. */
enum class AccelerometerSource {
    LINEAR_ACCELERATION,
    ACCELEROMETER_HIGH_PASS,
    UNAVAILABLE
}

/** Amostra filtrada de aceleração nos 3 eixos e sua magnitude resultante (m/s²). */
data class AccelerometerReading(
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val magnitude: Float = 0f,
    val source: AccelerometerSource = AccelerometerSource.UNAVAILABLE,
    val sensorName: String? = null
)

/** Abstração reativa para leitura de intensidade de movimento via acelerômetro. */
interface AccelerometerTracker {
    fun activeSource(): AccelerometerSource
    fun observeReadings(): Flow<AccelerometerReading>
}

/**
 * Implementação Android do [AccelerometerTracker].
 *
 * Prioriza o sensor virtual [Sensor.TYPE_LINEAR_ACCELERATION] (já compensado por giroscópio/gravidade);
 * em aparelhos sem ele, aplica um filtro passa-alta sobre [Sensor.TYPE_ACCELEROMETER] seguido
 * de suavização exponencial e zona morta para zerar micro-vibrações em repouso.
 */
@Singleton
class AndroidAccelerometerTracker @Inject constructor(
    @param:ApplicationContext private val context: Context
) : AccelerometerTracker {

    private val sensorManager: SensorManager?
        get() = context.getSystemService(SensorManager::class.java)

    override fun activeSource(): AccelerometerSource {
        val manager = sensorManager ?: return AccelerometerSource.UNAVAILABLE
        return when {
            manager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION) != null ->
                AccelerometerSource.LINEAR_ACCELERATION
            manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null ->
                AccelerometerSource.ACCELEROMETER_HIGH_PASS
            else -> AccelerometerSource.UNAVAILABLE
        }
    }

    override fun observeReadings(): Flow<AccelerometerReading> = callbackFlow {
        val manager = sensorManager
        if (manager == null) {
            trySend(AccelerometerReading(source = AccelerometerSource.UNAVAILABLE))
            close()
            return@callbackFlow
        }

        val linearSensor = manager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
        val rawSensor = if (linearSensor == null) {
            manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        } else {
            null
        }

        val activeSensor = linearSensor ?: rawSensor
        val source = when {
            linearSensor != null -> AccelerometerSource.LINEAR_ACCELERATION
            rawSensor != null -> AccelerometerSource.ACCELEROMETER_HIGH_PASS
            else -> AccelerometerSource.UNAVAILABLE
        }

        if (activeSensor == null) {
            trySend(AccelerometerReading(source = AccelerometerSource.UNAVAILABLE))
            close()
            return@callbackFlow
        }

        trySend(
            AccelerometerReading(
                source = source,
                sensorName = activeSensor.name
            )
        )

        val gravity = FloatArray(3)
        var gravityInitialized = false
        val smoothed = FloatArray(3)
        var smoothedInitialized = false
        var lastWasZero = true
        val highPassAlpha = GameRules.ACCELEROMETER_HIGH_PASS_ALPHA
        val smoothAlpha = GameRules.ACCELEROMETER_SMOOTHING_ALPHA

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.values.size < 3) return
                val rawX: Float
                val rawY: Float
                val rawZ: Float

                if (source == AccelerometerSource.ACCELEROMETER_HIGH_PASS) {
                    // Estima a componente estática da gravidade via filtro passa-baixa e subtrai do bruto.
                    if (!gravityInitialized) {
                        gravity[0] = event.values[0]
                        gravity[1] = event.values[1]
                        gravity[2] = event.values[2]
                        gravityInitialized = true
                    } else {
                        gravity[0] = highPassAlpha * gravity[0] + (1f - highPassAlpha) * event.values[0]
                        gravity[1] = highPassAlpha * gravity[1] + (1f - highPassAlpha) * event.values[1]
                        gravity[2] = highPassAlpha * gravity[2] + (1f - highPassAlpha) * event.values[2]
                    }
                    rawX = event.values[0] - gravity[0]
                    rawY = event.values[1] - gravity[1]
                    rawZ = event.values[2] - gravity[2]
                } else {
                    rawX = event.values[0]
                    rawY = event.values[1]
                    rawZ = event.values[2]
                }

                if (!smoothedInitialized) {
                    smoothed[0] = rawX
                    smoothed[1] = rawY
                    smoothed[2] = rawZ
                    smoothedInitialized = true
                } else {
                    smoothed[0] = smoothed[0] + smoothAlpha * (rawX - smoothed[0])
                    smoothed[1] = smoothed[1] + smoothAlpha * (rawY - smoothed[1])
                    smoothed[2] = smoothed[2] + smoothAlpha * (rawZ - smoothed[2])
                }

                val ax = if (abs(smoothed[0]) < GameRules.ACCELEROMETER_AXIS_DEADZONE) 0f else smoothed[0]
                val ay = if (abs(smoothed[1]) < GameRules.ACCELEROMETER_AXIS_DEADZONE) 0f else smoothed[1]
                val az = if (abs(smoothed[2]) < GameRules.ACCELEROMETER_AXIS_DEADZONE) 0f else smoothed[2]

                val rawMagnitude = sqrt((ax * ax + ay * ay + az * az).toDouble()).toFloat()
                val isBelowFloor = rawMagnitude < GameRules.ACCELEROMETER_MAGNITUDE_DEADZONE
                // Suprime emissões consecutivas de zero para economizar recomposições/CPU em repouso.
                if (isBelowFloor && lastWasZero) return
                lastWasZero = isBelowFloor

                trySend(
                    AccelerometerReading(
                        x = if (isBelowFloor) 0f else ax,
                        y = if (isBelowFloor) 0f else ay,
                        z = if (isBelowFloor) 0f else az,
                        magnitude = if (isBelowFloor) 0f else rawMagnitude,
                        source = source,
                        sensorName = activeSensor.name
                    )
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        manager.registerListener(listener, activeSensor, SensorManager.SENSOR_DELAY_UI)
        awaitClose {
            manager.unregisterListener(listener)
        }
    }
}
