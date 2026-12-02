package com.moviclub.app.core.tracking

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.SystemClock
import com.moviclub.app.core.domain.model.GymExercise
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.WorkoutRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class TrackingState(
    val seconds: Long = 0,
    val steps: Int = 0,
    val distanceKm: Double = 0.0,
    val points: Int = 0,
    val paused: Boolean = false,
    val exercises: List<GymExercise> = emptyList()
) {
    val timeText get() = "%02d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60)
    val distanceText get() = "%.2f".format(distanceKm)
}

class WorkoutTracker(
    context: Context,
    private val modality: Modality,
    private val _state: MutableStateFlow<TrackingState>
) : SensorEventListener, LocationListener {    private val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val locations = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val scope = CoroutineScope(Dispatchers.Main)
    private var job: Job? = null
    private val startedAt = System.currentTimeMillis()
    private var lastRawSteps = -1f
    private var lastStepAt = 0L
    private var lastLocation: Location? = null
    private var activeSeconds = 0L
    private val pointsPerMinute = if (modality == Modality.RUNNING) 2 else 1

    @SuppressLint("MissingPermission")
    fun start() {
        if (modality.usesLocation) {
            sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
                ?.let { sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_UI) }
            locations.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 3f, this)
        }
        job = scope.launch {
            while (true) {
                delay(1000)
                if (_state.value.paused) continue
                if (modality.usesLocation && SystemClock.elapsedRealtime() - lastStepAt < 10_000) activeSeconds++
                _state.update { it.copy(seconds = it.seconds + 1, points = if (modality.usesLocation) (activeSeconds / 60).toInt() * pointsPerMinute else it.points) }
            }
        }
    }

    fun togglePause() {
        lastLocation = null // evita salto de distância ao retomar
        lastRawSteps = -1f
        _state.update { it.copy(paused = !it.paused) }
    }

    fun stop(): WorkoutRecord {
        job?.cancel()
        sensors.unregisterListener(this)
        locations.removeUpdates(this)
        val s = _state.value
        return WorkoutRecord(UUID.randomUUID().toString(), modality.name, startedAt, System.currentTimeMillis(), s.seconds, s.steps, s.distanceKm, s.points, s.exercises)    }

    override fun onSensorChanged(e: SensorEvent) {
        val raw = e.values[0]
        if (!_state.value.paused && lastRawSteps >= 0 && raw > lastRawSteps) {
            lastStepAt = SystemClock.elapsedRealtime()
            _state.update { it.copy(steps = it.steps + (raw - lastRawSteps).toInt()) }
        }
        lastRawSteps = raw
    }

    override fun onLocationChanged(loc: Location) {
        if (_state.value.paused) return
        lastLocation?.let { prev -> _state.update { it.copy(distanceKm = it.distanceKm + prev.distanceTo(loc) / 1000.0) } }
        lastLocation = loc
    }

    override fun onAccuracyChanged(s: Sensor?, a: Int) = Unit
}