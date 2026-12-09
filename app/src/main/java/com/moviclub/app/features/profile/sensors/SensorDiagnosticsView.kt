package com.moviclub.app.features.profile.sensors

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.SensorSensitivity
import com.moviclub.app.core.hardware.sensor.AccelerometerSource
import com.moviclub.app.core.hardware.sensor.GpsSignalStatus
import com.moviclub.app.core.hardware.sensor.StepDetectorSource
import com.moviclub.app.core.theme.MoviClubTheme
import java.util.Locale

/**
 * Tela de diagnóstico e calibração de hardware em tempo real.
 * Exibe eixos X/Y/Z e magnitude do acelerômetro, contador de teste de passos (hardware ou fallback),
 * telemetria de sinal GPS e seletor de sensibilidade de picos.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SensorDiagnosticsView(
    uiState: SensorDiagnosticsUiState,
    onAction: (SensorDiagnosticsAction) -> Unit,
    onRequestActivityPermission: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        text = "Sensores e Calibração",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            AccelerometerDiagnosticsCard(uiState = uiState)

            StepDetectorDiagnosticsCard(
                uiState = uiState,
                onResetClick = { onAction(SensorDiagnosticsAction.ResetStepTestClicked) },
                onRequestPermissionClick = onRequestActivityPermission
            )

            GpsDiagnosticsCard(
                uiState = uiState,
                onRequestLocationPermission = onRequestLocationPermission,
                onOpenLocationSettings = onOpenLocationSettings
            )

            SensitivityCalibrationCard(
                selected = uiState.sensitivity,
                onSelect = { onAction(SensorDiagnosticsAction.SensitivitySelected(it)) }
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun AccelerometerDiagnosticsCard(uiState: SensorDiagnosticsUiState) {
    val (sourceLabel, badgeBg, badgeFg) = when (uiState.accelSource) {
        AccelerometerSource.LINEAR_ACCELERATION -> Triple(
            "Linear Acceleration",
            MoviClubTheme.colors.successContainer,
            MoviClubTheme.colors.success
        )
        AccelerometerSource.ACCELEROMETER_HIGH_PASS -> Triple(
            "Passa-alta (${GameRules.ACCELEROMETER_HIGH_PASS_ALPHA})",
            MoviClubTheme.colors.warningContainer,
            MoviClubTheme.colors.warning
        )
        AccelerometerSource.UNAVAILABLE -> Triple(
            "Indisponível",
            MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
            MaterialTheme.colorScheme.error
        )
    }

    val normalizedMagnitude by animateFloatAsState(
        targetValue = (uiState.accelMagnitude / GameRules.ACCELEROMETER_MAX_DISPLAY_MAGNITUDE)
            .coerceIn(0f, 1f),
        label = "accel_bar_progress"
    )

    SensorSectionCard(
        icon = Icons.Outlined.Sensors,
        title = "Acelerômetro",
        badgeText = sourceLabel,
        badgeContainer = badgeBg,
        badgeContent = badgeFg
    ) {
        if (!uiState.accelSensorName.isNullOrBlank()) {
            Text(
                text = uiState.accelSensorName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AxisReadingTile("EIXO X", formatFloat(uiState.accelX), Modifier.weight(1f))
            AxisReadingTile("EIXO Y", formatFloat(uiState.accelY), Modifier.weight(1f))
            AxisReadingTile("EIXO Z", formatFloat(uiState.accelZ), Modifier.weight(1f))
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "Magnitude (a)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${formatFloat(uiState.accelMagnitude)} m/s²",
                    style = MoviClubTheme.telemetry.medium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            LinearProgressIndicator(
                progress = { normalizedMagnitude },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )
        }
    }
}

@Composable
private fun StepDetectorDiagnosticsCard(
    uiState: SensorDiagnosticsUiState,
    onResetClick: () -> Unit,
    onRequestPermissionClick: () -> Unit
) {
    val (sourceLabel, badgeBg, badgeFg) = when (uiState.stepSource) {
        StepDetectorSource.HARDWARE_STEP_DETECTOR -> Triple(
            "Hardware",
            MoviClubTheme.colors.successContainer,
            MoviClubTheme.colors.success
        )
        StepDetectorSource.ACCELEROMETER_PEAK_FALLBACK -> Triple(
            "Fallback Picos",
            MoviClubTheme.colors.warningContainer,
            MoviClubTheme.colors.warning
        )
        StepDetectorSource.UNAVAILABLE -> Triple(
            "Indisponível",
            MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
            MaterialTheme.colorScheme.error
        )
    }

    SensorSectionCard(
        icon = Icons.AutoMirrored.Outlined.DirectionsWalk,
        title = "Detector de Passos",
        badgeText = sourceLabel,
        badgeContainer = badgeBg,
        badgeContent = badgeFg
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "PASSOS NO TESTE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${uiState.testStepCount}",
                    style = MoviClubTheme.telemetry.large,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            OutlinedButton(
                onClick = onResetClick,
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Icon(
                    imageVector = Icons.Outlined.RestartAlt,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.padding(horizontal = 3.dp))
                Text("Zerar teste")
            }
        }

        if (!uiState.hasActivityRecognitionPermission) {
            OutlinedButton(
                onClick = onRequestPermissionClick,
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
            ) {
                Text(
                    text = "Conceder permissão de Atividade Física",
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun GpsDiagnosticsCard(
    uiState: SensorDiagnosticsUiState,
    onRequestLocationPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit
) {
    val (statusLabel, badgeBg, badgeFg) = when (uiState.gpsStatus) {
        GpsSignalStatus.LOCKED_PRECISE -> Triple(
            "Preciso (≤ ${GameRules.GPS_MAX_ACCURACY_METERS.toInt()}m)",
            MoviClubTheme.colors.successContainer,
            MoviClubTheme.colors.success
        )
        GpsSignalStatus.LOW_ACCURACY -> Triple(
            "Baixa precisão",
            MoviClubTheme.colors.warningContainer,
            MoviClubTheme.colors.warning
        )
        GpsSignalStatus.SEARCHING -> Triple(
            "Buscando sinal",
            MoviClubTheme.colors.warningContainer,
            MoviClubTheme.colors.warning
        )
        GpsSignalStatus.PROVIDER_DISABLED -> Triple(
            "GPS desligado",
            MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
            MaterialTheme.colorScheme.error
        )
        GpsSignalStatus.PERMISSION_DENIED -> Triple(
            "Sem permissão",
            MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
            MaterialTheme.colorScheme.error
        )
    }

    SensorSectionCard(
        icon = Icons.Outlined.LocationOn,
        title = "GPS / Localização",
        badgeText = statusLabel,
        badgeContainer = badgeBg,
        badgeContent = badgeFg
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AxisReadingTile(
                label = "LATITUDE",
                value = uiState.latitude?.let { formatCoord(it) } ?: "—",
                modifier = Modifier.weight(1f)
            )
            AxisReadingTile(
                label = "LONGITUDE",
                value = uiState.longitude?.let { formatCoord(it) } ?: "—",
                modifier = Modifier.weight(1f)
            )
            AxisReadingTile(
                label = "PRECISÃO",
                value = uiState.accuracyMeters?.let { "± ${it.toInt()}m" } ?: "—",
                modifier = Modifier.weight(1f)
            )
        }

        if (!uiState.hasLocationPermission) {
            OutlinedButton(
                onClick = onRequestLocationPermission,
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
            ) {
                Text(
                    text = "Conceder permissão de Localização",
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        } else if (!uiState.isGpsProviderEnabled || uiState.gpsStatus == GpsSignalStatus.PROVIDER_DISABLED) {
            OutlinedButton(
                onClick = onOpenLocationSettings,
                modifier = Modifier.fillMaxWidth(),
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
            ) {
                Text(
                    text = "Ativar GPS nas configurações",
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun SensitivityCalibrationCard(
    selected: SensorSensitivity,
    onSelect: (SensorSensitivity) -> Unit
) {
    SensorSectionCard(
        icon = Icons.Outlined.Tune,
        title = "Sensibilidade de Passos",
        badgeText = "Limiar ${selected.stepThreshold}",
        badgeContainer = MaterialTheme.colorScheme.secondaryContainer,
        badgeContent = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Text(
            text = "Ajusta o limiar de picos do acelerômetro quando o aparelho não usa o detector de passos dedicado.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SensitivityOptionCard(
                title = "Padrão (${SensorSensitivity.STANDARD.stepThreshold})",
                subtitle = "Menos falsos positivos",
                selected = selected == SensorSensitivity.STANDARD,
                onClick = { onSelect(SensorSensitivity.STANDARD) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            SensitivityOptionCard(
                title = "Alta (${SensorSensitivity.HIGH.stepThreshold})",
                subtitle = "Passos mais leves",
                selected = selected == SensorSensitivity.HIGH,
                onClick = { onSelect(SensorSensitivity.HIGH) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
    }
}

@Composable
private fun SensitivityOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MoviClubTheme.telemetry.medium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SensorSectionCard(
    icon: ImageVector,
    title: String,
    badgeText: String,
    badgeContainer: Color,
    badgeContent: Color,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = badgeContent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .background(badgeContainer, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            content()
        }
    }
}

@Composable
private fun AxisReadingTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MoviClubTheme.telemetry.medium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1
        )
    }
}

private fun formatFloat(value: Float): String =
    String.format(Locale.US, "%.2f", value)

private fun formatCoord(value: Double): String =
    String.format(Locale.US, "%.4f", value)

@Preview(showBackground = true, heightDp = 1100)
@Composable
private fun SensorDiagnosticsViewPreview() {
    MoviClubTheme {
        SensorDiagnosticsView(
            uiState = SensorDiagnosticsUiState(
                accelX = 0.42f,
                accelY = -1.15f,
                accelZ = 0.88f,
                accelMagnitude = 1.51f,
                accelSource = AccelerometerSource.LINEAR_ACCELERATION,
                accelSensorName = "Linear Acceleration Sensor",
                stepSource = StepDetectorSource.HARDWARE_STEP_DETECTOR,
                testStepCount = 12,
                hasActivityRecognitionPermission = true,
                gpsStatus = GpsSignalStatus.LOCKED_PRECISE,
                latitude = -23.5505,
                longitude = -46.6333,
                accuracyMeters = 8.5f,
                hasLocationPermission = true,
                isGpsProviderEnabled = true,
                sensitivity = SensorSensitivity.STANDARD
            ),
            onAction = {},
            onRequestActivityPermission = {},
            onRequestLocationPermission = {},
            onOpenLocationSettings = {},
            onNavigateBack = {}
        )
    }
}
