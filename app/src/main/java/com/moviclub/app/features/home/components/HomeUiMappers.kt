package com.moviclub.app.features.home.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.ui.graphics.vector.ImageVector
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.Workout
import com.moviclub.app.features.home.ActiveFriendSummary
import com.moviclub.app.features.home.HomeSyncDisplayStatus
import com.moviclub.app.features.home.WeekDayStatus
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val PtBr: Locale = Locale.forLanguageTag("pt-BR")
private val DateTimeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd MMM • HH:mm", PtBr)
private val DayMonthHourMinuteFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM 'às' HH:mm", PtBr)
private val HourMinuteFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", PtBr)

/** Extrai o primeiro nome para a saudação curta ("Olá, Allan"). */
internal fun formatFirstName(displayName: String): String =
    displayName.trim().split(Regex("\\s+")).firstOrNull { it.isNotBlank() } ?: "Atleta"

/** Formata o resumo da seção "Amigos Hoje" (ex.: "Ana, Lucas e +2 treinaram hoje"). */
internal fun formatFriendsTodaySummary(friends: List<ActiveFriendSummary>): String {
    val firstNames = friends.map { formatFirstName(it.displayName) }
    return when (firstNames.size) {
        0 -> "Nenhum amigo treinou hoje ainda"
        1 -> "${firstNames[0]} treinou hoje"
        2 -> "${firstNames[0]} e ${firstNames[1]} treinaram hoje"
        else -> {
            val remaining = firstNames.size - 2
            "${firstNames[0]}, ${firstNames[1]} e +$remaining treinaram hoje"
        }
    }
}

/** Formata o timestamp da última sincronização social em "HH:MM". */
internal fun formatHourMinute(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String? =
    if (epochMillis <= 0L) {
        null
    } else {
        HourMinuteFormat.format(Instant.ofEpochMilli(epochMillis).atZone(zoneId))
    }

/** Selo discreto exibido nos blocos sociais quando o app está sem rede. */
internal fun formatOfflineCacheLabel(updatedAt: String?): String =
    if (updatedAt.isNullOrBlank()) "Offline • Dados em cache" else "Offline • Atualizado às $updatedAt"

/** Formata data/hora do último treino. */
internal fun formatWorkoutDate(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
    DateTimeFormat.format(Instant.ofEpochMilli(epochMillis).atZone(zoneId)).replace(".", "")

/** Monta os 7 círculos da semana (S T Q Q S S D) a partir dos treinos salvos no Room. */
internal fun buildWeekTimeline(
    workouts: List<Workout>,
    today: LocalDate,
    zoneId: ZoneId = ZoneId.systemDefault()
): List<WeekDayStatus> {
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val workoutDates = workouts
        .map { Instant.ofEpochMilli(it.startedAt).atZone(zoneId).toLocalDate() }
        .toSet()
    val labels = listOf("S", "T", "Q", "Q", "S", "S", "D")

    return labels.mapIndexed { offset, label ->
        val date = monday.plusDays(offset.toLong())
        WeekDayStatus(
            shortLabel = label,
            hasWorkout = date in workoutDates,
            isToday = date == today
        )
    }
}

internal val Modality.homeIcon: ImageVector
    get() = when (this) {
        Modality.WALKING -> Icons.AutoMirrored.Outlined.DirectionsWalk
        Modality.RUNNING -> Icons.AutoMirrored.Outlined.DirectionsRun
        Modality.GYM -> Icons.Outlined.FitnessCenter
    }

/**
 * Resolve a precedência visual do indicador de nuvem da Home:
 * sincronização ativa > offline > erro > pendência > tudo sincronizado.
 */
internal fun resolveHomeSyncDisplayStatus(
    isOnline: Boolean,
    isSyncing: Boolean,
    pendingCount: Int,
    failedCount: Int
): HomeSyncDisplayStatus = when {
    isSyncing -> HomeSyncDisplayStatus.SYNCING
    !isOnline -> HomeSyncDisplayStatus.OFFLINE
    failedCount > 0 -> HomeSyncDisplayStatus.ERROR
    pendingCount > 0 -> HomeSyncDisplayStatus.PENDING
    else -> HomeSyncDisplayStatus.SYNCED
}

/** Formata o timestamp da última sincronização de treinos de forma relativa ao dia atual. */
internal fun formatLastSyncLabel(
    epochMillis: Long,
    zoneId: ZoneId = ZoneId.systemDefault()
): String? {
    if (epochMillis <= 0L) return null
    val zoned = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
    val today = LocalDate.now(zoneId)
    return if (zoned.toLocalDate() == today) {
        "hoje às ${HourMinuteFormat.format(zoned)}"
    } else {
        DayMonthHourMinuteFormat.format(zoned)
    }
}