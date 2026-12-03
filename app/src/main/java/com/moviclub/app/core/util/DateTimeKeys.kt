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

    fun currentWeekKey(zoneId: ZoneId = ZoneId.systemDefault()): String {
        val date = LocalDate.now(zoneId)
        val weekFields = WeekFields.ISO
        val weekYear = date.get(weekFields.weekBasedYear())
        val weekNumber = date.get(weekFields.weekOfWeekBasedYear())
        return "%04d-W%02d".format(weekYear, weekNumber)
    }

    fun monthKeyFromEpochMillis(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String = YearMonth.from(Instant.ofEpochMilli(epochMillis).atZone(zoneId)).toString()
}
