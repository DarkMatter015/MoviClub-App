package com.moviclub.app.features.profile.sensors

import androidx.compose.runtime.Immutable
import com.moviclub.app.core.domain.model.SensorSensitivity
import com.moviclub.app.core.hardware.sensor.AccelerometerSource
import com.moviclub.app.core.hardware.sensor.GpsSignalStatus
import com.moviclub.app.core.hardware.sensor.StepDetectorSource

@Immutable
data class SensorDiagnosticsUiState(
    val accelX: Float = 0f,
    val accelY: Float = 0f,
    val accelZ: Float = 0f,
    val accelMagnitude: Float = 0f,
    val accelSource: AccelerometerSource = AccelerometerSource.UNAVAILABLE,
    val accelSensorName: String? = null,
    val stepSource: StepDetectorSource = StepDetectorSource.UNAVAILABLE,
    val testStepCount: Int = 0,
    val hasActivityRecognitionPermission: Boolean = false,
    val gpsStatus: GpsSignalStatus = GpsSignalStatus.PERMISSION_DENIED,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val hasLocationPermission: Boolean = false,
    val isGpsProviderEnabled: Boolean = false,
    val sensitivity: SensorSensitivity = SensorSensitivity.STANDARD
)

sealed interface SensorDiagnosticsAction {
    data class PermissionsUpdated(
        val hasActivityRecognition: Boolean,
        val hasLocation: Boolean
    ) : SensorDiagnosticsAction
    data object ResetStepTestClicked : SensorDiagnosticsAction
    data class SensitivitySelected(val sensitivity: SensorSensitivity) : SensorDiagnosticsAction
}
