package com.moviclub.app.features.workout.components

import com.moviclub.app.core.domain.model.CompletedGymExercise
import com.moviclub.app.core.domain.model.Modality
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val PtBr: Locale = Locale.forLanguageTag("pt-BR")
private val FullDateTimeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm", PtBr)
private val ShortDateTimeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM HH:mm", PtBr)

internal fun formatChronometer(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val h = safe / 3600L
    val m = (safe % 3600L) / 60L
    val s = safe % 60L
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
}

internal fun formatHumanDuration(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val h = safe / 3600L
    val m = (safe % 3600L) / 60L
    val s = safe % 60L
    return when {
        h > 0 -> String.format(PtBr, "%dh %02dmin", h, m)
        m > 0 -> String.format(PtBr, "%dmin %02ds", m, s)
        else -> "${s}s"
    }
}

internal fun formatDistanceKm(distanceMeters: Double): String =
    String.format(PtBr, "%.2f", distanceMeters.coerceAtLeast(0.0) / 1000.0)

internal fun formatPaceMinPerKm(paceSecPerKm: Int?): String {
    if (paceSecPerKm == null || paceSecPerKm <= 0) return "—:—"
    val min = paceSecPerKm / 60
    val sec = paceSecPerKm % 60
    return String.format(Locale.US, "%d:%02d", min, sec)
}

/**
 * Calcula o pace médio em seg/km com corte mínimo de 50 m para evitar distorções por ruído de GPS
 * e clamp entre 1:00/km e 60:00/km.
 */
internal fun computePaceSecPerKm(activeDurationSec: Long, distanceMeters: Double): Int? {
    if (activeDurationSec <= 0L || distanceMeters < 50.0) return null
    val km = distanceMeters / 1000.0
    return (activeDurationSec / km).toInt().coerceIn(60, 3600)
}

/** Retorna cadência em passos/min, omitindo valores instáveis nos primeiros 10 segundos. */
internal fun formatCadence(steps: Int, activeDurationSec: Long): String {
    if (activeDurationSec < 10L || steps <= 0) return "—"
    val spm = ((steps * 60.0) / activeDurationSec).roundToInt().coerceAtLeast(0)
    return "$spm"
}

internal fun formatAverageSpeedKmh(activeDurationSec: Long, distanceMeters: Double): String {
    if (activeDurationSec <= 0L || distanceMeters < 10.0) return "0,0"
    val speedKmh = (distanceMeters / 1000.0) / (activeDurationSec / 3600.0)
    return String.format(PtBr, "%.1f", speedKmh.coerceAtLeast(0.0))
}

/**
 * Conta exercícios efetivamente realizados: prioriza os com ao menos 1 série concluída e usa
 * carga > 0 kg como fallback caso o usuário não tenha marcado os checkboxes.
 */
internal fun countPerformedExercises(exercises: List<CompletedGymExercise>): Int {
    val completed = exercises.count { it.completedSetsCount > 0 }
    return if (completed > 0) {
        completed
    } else {
        exercises.count { ex -> ex.sets.any { it.weightKg > 0.0 } }
    }
}

internal fun formatVolumeKg(volumeKg: Double): String =
    if (volumeKg >= 1000.0) {
        String.format(PtBr, "%,.0f", volumeKg)
    } else if (volumeKg % 1.0 == 0.0) {
        volumeKg.toInt().toString()
    } else {
        String.format(PtBr, "%.1f", volumeKg)
    }

internal fun formatCompactWeight(weightKg: Double): String {
    val formatted = String.format(Locale.US, "%.2f", weightKg.coerceAtLeast(0.0))
    return formatted.trimEnd('0').trimEnd('.')
}

internal fun formatMultiplier(modality: Modality): String =
    String.format(Locale.US, "%.1f×", modality.multiplier)

internal fun formatFullDateTime(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
    FullDateTimeFormat.format(Instant.ofEpochMilli(epochMillis).atZone(zoneId))

internal fun formatShortDateTime(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
    ShortDateTimeFormat.format(Instant.ofEpochMilli(epochMillis).atZone(zoneId))
