package com.moviclub.app.core.domain.model

enum class WeeklyGoalType {
    WORKOUTS_COUNT,
    POINTS;

    companion object {
        fun fromNameOrDefault(value: String?): WeeklyGoalType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: WORKOUTS_COUNT
    }
}
