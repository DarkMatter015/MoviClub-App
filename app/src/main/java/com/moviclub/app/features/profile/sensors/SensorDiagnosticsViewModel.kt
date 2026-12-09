package com.moviclub.app.features.profile.sensors

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.repository.UserRepository
import com.moviclub.app.core.domain.model.SensorSensitivity
import com.moviclub.app.core.hardware.sensor.AccelerometerReading
import com.moviclub.app.core.hardware.sensor.AccelerometerTracker
import com.moviclub.app.core.hardware.sensor.LocationReading
import com.moviclub.app.core.hardware.sensor.LocationTracker
import com.moviclub.app.core.hardware.sensor.StepCounterTracker
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel da tela de diagnóstico ao vivo e calibração de sensores.
 *
 * Conecta fluxos em tempo real do acelerômetro, detector/contador de passos (com fallback por picos
 * de aceleração ajustado pela [SensorSensitivity]) e GPS, reiniciando coletores automaticamente
 * quando permissões de runtime ou configurações de sensibilidade mudam.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SensorDiagnosticsViewModel @Inject constructor(
    private val accelerometerTracker: AccelerometerTracker,
    private val stepCounterTracker: StepCounterTracker,
    private val locationTracker: LocationTracker,
    private val userRepository: UserRepository
) : ViewModel() {

    // O `refreshTick` força reemissão mesmo que os booleanos de permissão não mudem, permitindo
    // reativar o coletor de localização quando o usuário retorna após ligar o GPS nas Configurações.
    private data class PermissionSnapshot(
        val hasActivityRecognition: Boolean = false,
        val hasLocation: Boolean = false,
        val refreshTick: Int = 0
    )

    private val permissionsState = MutableStateFlow(PermissionSnapshot())
    private val testStepCount = MutableStateFlow(0)

    private val sensitivityFlow = userRepository.observeUserPreferences()
        .map { it.sensorSensitivity }
        .distinctUntilChanged()

    private val accelerometerFlow: StateFlow<AccelerometerReading> =
        accelerometerTracker.observeReadings()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = AccelerometerReading(source = accelerometerTracker.activeSource())
            )

    private val locationFlow: StateFlow<LocationReading> =
        permissionsState
            .flatMapLatest { snapshot ->
                locationTracker.observeLocation(hasLocationPermission = snapshot.hasLocation)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = LocationReading()
            )

    init {
        viewModelScope.launch {
            // Conta eventos individuais de passo para o teste ao vivo; reinicia a inscrição quando a
            // permissão ACTIVITY_RECOGNITION muda para alternar entre hardware e fallback sem restart.
            permissionsState
                .map { it.hasActivityRecognition }
                .distinctUntilChanged()
                .flatMapLatest { hasActivityPermission ->
                    stepCounterTracker.observeSteps(
                        sensitivity = sensitivityFlow,
                        hasActivityRecognitionPermission = hasActivityPermission
                    )
                }
                .collect {
                    testStepCount.update { count -> count + 1 }
                }
        }
    }

    val uiState: StateFlow<SensorDiagnosticsUiState> = combine(
        accelerometerFlow,
        locationFlow,
        testStepCount,
        sensitivityFlow,
        permissionsState
    ) { accel, location, steps, sensitivity, perms ->
        SensorDiagnosticsUiState(
            accelX = accel.x,
            accelY = accel.y,
            accelZ = accel.z,
            accelMagnitude = accel.magnitude,
            accelSource = accel.source,
            accelSensorName = accel.sensorName,
            stepSource = stepCounterTracker.activeSource(perms.hasActivityRecognition),
            testStepCount = steps,
            hasActivityRecognitionPermission = perms.hasActivityRecognition,
            gpsStatus = location.status,
            latitude = location.latitude,
            longitude = location.longitude,
            accuracyMeters = location.accuracyMeters,
            hasLocationPermission = perms.hasLocation,
            isGpsProviderEnabled = locationTracker.isLocationProviderEnabled(),
            sensitivity = sensitivity
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SensorDiagnosticsUiState(
            accelSource = accelerometerTracker.activeSource(),
            stepSource = stepCounterTracker.activeSource(false),
            isGpsProviderEnabled = locationTracker.isLocationProviderEnabled()
        )
    )

    fun onAction(action: SensorDiagnosticsAction) {
        when (action) {
            is SensorDiagnosticsAction.PermissionsUpdated -> {
                permissionsState.update { current ->
                    PermissionSnapshot(
                        hasActivityRecognition = action.hasActivityRecognition,
                        hasLocation = action.hasLocation,
                        refreshTick = current.refreshTick + 1
                    )
                }
            }
            SensorDiagnosticsAction.ResetStepTestClicked -> {
                testStepCount.value = 0
            }
            is SensorDiagnosticsAction.SensitivitySelected -> {
                viewModelScope.launch {
                    userRepository.setSensorSensitivity(action.sensitivity)
                }
            }
        }
    }
}
