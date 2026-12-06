package com.moviclub.app.core.util

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.WeekFields

object DateTimeKeys {
    fun currentMonthKey(zoneId: ZoneId = ZoneId.systemDefault()): String =
        YearMonth.now(zoneId).toString()

    fun todayLocalDateKey(zoneId: ZoneId = ZoneId.systemDefault()): String =
        LocalDate.now(zoneId).toString()

    fun currentWeekKey(zoneId: ZoneId = ZoneId.systemDefault()): String =
        weekKeyFromLocalDate(LocalDate.now(zoneId))

    fun monthKeyFromEpochMillis(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String = YearMonth.from(Instant.ofEpochMilli(epochMillis).atZone(zoneId)).toString()

    fun weekKeyFromEpochMillis(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String = weekKeyFromLocalDate(Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate())

    fun effectiveStreak(
        currentStreak: Int,
        lastWorkoutDate: String?,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Int {
        if (currentStreak <= 0 || lastWorkoutDate.isNullOrBlank()) return 0
        val parsed = runCatching { LocalDate.parse(lastWorkoutDate) }.getOrNull() ?: return 0
        val yesterday = LocalDate.now(zoneId).minusDays(1)
        return if (parsed.isBefore(yesterday)) 0 else currentStreak
    }

    private fun weekKeyFromLocalDate(date: LocalDate): String {
        val weekFields = WeekFields.ISO
        val weekYear = date.get(weekFields.weekBasedYear())
        val weekNumber = date.get(weekFields.weekOfWeekBasedYear())
        return "%04d-W%02d".format(weekYear, weekNumber)
    }
}
