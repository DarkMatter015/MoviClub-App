package com.moviclub.app.features.profile.sensors

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.SensorSensitivity
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.profile.components.ProfileSubScreenScaffold
import java.util.Locale

@Composable
fun SensorDiagnosticsView(
    uiState: SensorDiagnosticsUiState,
    onAction: (SensorDiagnosticsAction) -> Unit,
    modifier: Modifier = Modifier
) {
    ProfileSubScreenScaffold(
        title = "Sensores e Calibração",
        onNavigateBack = { onAction(SensorDiagnosticsAction.Back) },
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AccelerometerCard(uiState = uiState)
            StepDetectorCard(
                uiState = uiState,
                onReset = { onAction(SensorDiagnosticsAction.ResetStepTest) }
            )
            GpsCard(uiState = uiState)
            SensitivityCard(
                selected = uiState.sensitivity,
                onSelect = { onAction(SensorDiagnosticsAction.SelectSensitivity(it)) }
            )
        }
    }
}

@Composable
private fun AccelerometerCard(
    uiState: SensorDiagnosticsUiState,
    modifier: Modifier = Modifier
) {
    DiagnosticCard(
        title = "Acelerômetro",
        subtitle = uiState.accelerometerSource,
        statusLabel = if (uiState.accelerometerAvailable) "Ativo" else "Indisponível",
        isHealthy = uiState.accelerometerAvailable,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AxisValue("Eixo X", formatAxis(uiState.accelX), Modifier.weight(1f))
            AxisValue("Eixo Y", formatAxis(uiState.accelY), Modifier.weight(1f))
            AxisValue("Eixo Z", formatAxis(uiState.accelZ), Modifier.weight(1f))
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "Magnitude resultante (a)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${formatAxis(uiState.magnitude)} m/s²",
                    style = MoviClubTheme.telemetry.medium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            LinearProgressIndicator(
                progress = { uiState.normalizedMagnitude },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {}
            )
        }
    }
}

@Composable
private fun StepDetectorCard(
    uiState: SensorDiagnosticsUiState,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sourceLabel = when {
        uiState.usesHardwareStepDetector -> "Sensor de hardware (TYPE_STEP_DETECTOR)"
        uiState.stepDetectorAvailable -> "Fallback por detecção de picos no acelerômetro"
        else -> "Sensor indisponível"
    }

    DiagnosticCard(
        title = "Detector de Passos",
        subtitle = sourceLabel,
        statusLabel = if (uiState.stepDetectorAvailable) "Pronto" else "Indisponível",
        isHealthy = uiState.stepDetectorAvailable,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = uiState.testSteps.toString(),
                    style = MoviClubTheme.telemetry.large,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Passos detectados no teste",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = onReset,
                shape = CircleShape
            ) {
                Text("Zerar teste")
            }
        }
    }
}

@Composable
private fun GpsCard(
    uiState: SensorDiagnosticsUiState,
    modifier: Modifier = Modifier
) {
    val isReady = uiState.hasLocationPermission && uiState.gpsProviderEnabled
    val statusText = when {
        !uiState.hasLocationPermission -> "Sem permissão"
        !uiState.gpsProviderEnabled -> "GPS desligado"
        else -> "Ativo"
    }
    val subtitle = when {
        !uiState.hasLocationPermission -> "Permissão de localização ainda não concedida"
        !uiState.gpsProviderEnabled -> "Ative a localização nas configurações do aparelho"
        else -> "Provedor GPS habilitado para Caminhada e Corrida"
    }
    val accuracyText = uiState.accuracyMeters?.let { meters ->
        val quality = if (meters <= 25f) "Sinal Bom" else "Sinal Fraco"
        "± ${meters.toInt()}m • $quality"
    } ?: "Aguardando fixação de sinal"

    DiagnosticCard(
        title = "GPS / Localização",
        subtitle = subtitle,
        statusLabel = statusText,
        isHealthy = isReady,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AxisValue("Latitude", formatCoord(uiState.latitude), Modifier.weight(1f))
            AxisValue("Longitude", formatCoord(uiState.longitude), Modifier.weight(1f))
        }
        Text(
            text = "Precisão: $accuracyText",
            style = MoviClubTheme.telemetry.small,
            color = if (uiState.accuracyMeters != null && uiState.accuracyMeters <= 25f) {
                MoviClubTheme.colors.success
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

@Composable
private fun SensitivityCard(
    selected: SensorSensitivity,
    onSelect: (SensorSensitivity) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Sensibilidade de Detecção", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "Ajuste caso seu aparelho possua acelerômetro menos sensível.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SensorSensitivity.entries.forEachIndexed { index, option ->
                    SegmentedButton(
                        selected = option == selected,
                        onClick = { onSelect(option) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = SensorSensitivity.entries.size
                        ),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = MaterialTheme.colorScheme.primary,
                            activeContentColor = MaterialTheme.colorScheme.onPrimary,
                            activeBorderColor = MaterialTheme.colorScheme.primary,
                            inactiveBorderColor = MaterialTheme.colorScheme.outline
                        ),
                        icon = {}
                    ) {
                        Text(option.displayName)
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticCard(
    title: String,
    subtitle: String,
    statusLabel: String,
    isHealthy: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isHealthy) MoviClubTheme.colors.success else MoviClubTheme.colors.warning
                )
            }
            content()
        }
    }
}

@Composable
private fun AxisValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MoviClubTheme.telemetry.medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun formatAxis(value: Float): String = String.format(Locale.US, "%.2f", value)

private fun formatCoord(value: Double?): String =
    value?.let { String.format(Locale.US, "%.5f", it) } ?: "—"

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun SensorDiagnosticsViewPreview() {
    MoviClubTheme {
        SensorDiagnosticsView(
            uiState = SensorDiagnosticsUiState(
                accelerometerSource = "Aceleração Linear (hardware)",
                accelerometerAvailable = true,
                accelX = 0.42f,
                accelY = 1.85f,
                accelZ = 0.91f,
                magnitude = 2.10f,
                usesHardwareStepDetector = true,
                stepDetectorAvailable = true,
                testSteps = 18,
                hasLocationPermission = true,
                gpsProviderEnabled = true,
                latitude = -23.55052,
                longitude = -46.63331,
                accuracyMeters = 8f
            ),
            onAction = {}
        )
    }
}
