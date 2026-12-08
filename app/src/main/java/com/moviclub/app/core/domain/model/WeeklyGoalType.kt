package com.moviclub.app.core.domain.model

enum class WeeklyGoalType(val displayName: String) {
    WORKOUTS_COUNT("Treinos"),
    POINTS("Pontos");

    companion object {
        fun fromNameOrDefault(value: String?): WeeklyGoalType =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: WORKOUTS_COUNT
    }
}
