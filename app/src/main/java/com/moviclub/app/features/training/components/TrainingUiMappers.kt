package com.moviclub.app.features.training.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.ui.graphics.vector.ImageVector
import com.moviclub.app.core.domain.model.Modality
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val PtBr: Locale = Locale.forLanguageTag("pt-BR")
private val DateTimeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM • HH:mm", PtBr)

/** Mapeia sensores exibidos nos cards de modalidade; não implica obrigatoriedade de permissão. */
enum class TrainingSensor(val label: String, val icon: ImageVector) {
    GPS("GPS", Icons.Outlined.LocationOn),
    STEPS("Passos", Icons.AutoMirrored.Outlined.DirectionsWalk),
    ACCELEROMETER("Acelerômetro", Icons.Outlined.Vibration),
    TIMER("Timer", Icons.Outlined.Timer)
}

internal val Modality.icon: ImageVector
    get() = when (this) {
        Modality.WALKING -> Icons.AutoMirrored.Outlined.DirectionsWalk
        Modality.RUNNING -> Icons.AutoMirrored.Outlined.DirectionsRun
        Modality.GYM -> Icons.Outlined.FitnessCenter
    }

internal val Modality.sensors: List<TrainingSensor>
    get() = when (this) {
        Modality.WALKING, Modality.RUNNING ->
            listOf(TrainingSensor.GPS, TrainingSensor.STEPS, TrainingSensor.ACCELEROMETER)
        Modality.GYM -> listOf(TrainingSensor.ACCELEROMETER, TrainingSensor.TIMER)
    }

/** Ex.: 1.0 -> "1.0×", 1.3 -> "1.3×". */
internal fun Modality.weightLabel(): String = String.format(Locale.US, "%.1f×", multiplier)

internal fun formatDateTime(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
    DateTimeFormat.format(Instant.ofEpochMilli(epochMillis).atZone(zoneId)).replace(".", "")

/** Ex.: 300 -> "5 min", 3900 -> "1h 05min". */
internal fun formatDuration(seconds: Long): String {
    val totalMinutes = seconds / 60
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return if (hours > 0) String.format(PtBr, "%dh %02dmin", hours, minutes) else "$minutes min"
}

/** Ex.: 5230.0 -> "5,23 km". */
internal fun formatDistance(meters: Double): String = String.format(PtBr, "%.2f km", meters / 1000.0)
