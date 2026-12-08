package com.moviclub.app.features.profile.sensors

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.local.prefs.UserPreferencesDataStore
import com.moviclub.app.core.domain.model.SensorSensitivity
import com.moviclub.app.core.hardware.sensor.SensorDiagnosticsMonitor
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@Immutable
data class SensorDiagnosticsUiState(
    val accelerometerSource: String = "Aguardando leitura...",
    val accelerometerAvailable: Boolean = false,
    val accelX: Float = 0f,
    val accelY: Float = 0f,
    val accelZ: Float = 0f,
    val magnitude: Float = 0f,
    val usesHardwareStepDetector: Boolean = false,
    val stepDetectorAvailable: Boolean = false,
    val testSteps: Int = 0,
    val hasLocationPermission: Boolean = false,
    val gpsProviderEnabled: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val sensitivity: SensorSensitivity = SensorSensitivity.STANDARD
) {
    /** Progresso normalizado (0f..1f) da barra de movimento (escala visual até 12 m/s²). */
    val normalizedMagnitude: Float
        get() = (magnitude / 12f).coerceIn(0f, 1f)
}

sealed interface SensorDiagnosticsAction {
    data class SelectSensitivity(val sensitivity: SensorSensitivity) : SensorDiagnosticsAction
    data object ResetStepTest : SensorDiagnosticsAction
    data object Back : SensorDiagnosticsAction
}

sealed interface SensorDiagnosticsEffect {
    data object NavigateBack : SensorDiagnosticsEffect
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SensorDiagnosticsViewModel @Inject constructor(
    sensorMonitor: SensorDiagnosticsMonitor,
    private val preferencesDataStore: UserPreferencesDataStore
) : ViewModel() {

    private val stepOffset = MutableStateFlow(0)
    private var latestRawSteps = 0

    private val sensitivityFlow: Flow<SensorSensitivity> =
        preferencesDataStore.sensorSensitivity.map { SensorSensitivity.fromNameOrDefault(it) }

    private val effects = Channel<SensorDiagnosticsEffect>(Channel.BUFFERED)
    val effect: Flow<SensorDiagnosticsEffect> = effects.receiveAsFlow()

    val uiState: StateFlow<SensorDiagnosticsUiState> = combine(
        sensitivityFlow.flatMapLatest { selected -> sensorMonitor.observe(selected) },
        sensitivityFlow,
        stepOffset
    ) { snapshot, selectedSensitivity, offset ->
        latestRawSteps = snapshot.detectedSteps
        SensorDiagnosticsUiState(
            accelerometerSource = snapshot.accelerometerSource,
            accelerometerAvailable = snapshot.accelerometerAvailable,
            accelX = snapshot.accelX,
            accelY = snapshot.accelY,
            accelZ = snapshot.accelZ,
            magnitude = snapshot.magnitude,
            usesHardwareStepDetector = snapshot.usesHardwareStepDetector,
            stepDetectorAvailable = snapshot.stepDetectorAvailable,
            testSteps = (snapshot.detectedSteps - offset).coerceAtLeast(0),
            hasLocationPermission = snapshot.hasLocationPermission,
            gpsProviderEnabled = snapshot.gpsProviderEnabled,
            latitude = snapshot.latitude,
            longitude = snapshot.longitude,
            accuracyMeters = snapshot.accuracyMeters,
            sensitivity = selectedSensitivity
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SensorDiagnosticsUiState()
    )

    fun onAction(action: SensorDiagnosticsAction) {
        when (action) {
            is SensorDiagnosticsAction.SelectSensitivity -> {
                stepOffset.value = 0
                viewModelScope.launch {
                    preferencesDataStore.setSensorSensitivity(action.sensitivity.name)
                }
            }

            SensorDiagnosticsAction.ResetStepTest -> {
                stepOffset.value = latestRawSteps
            }

            SensorDiagnosticsAction.Back -> {
                viewModelScope.launch { effects.send(SensorDiagnosticsEffect.NavigateBack) }
            }
        }
    }
}
