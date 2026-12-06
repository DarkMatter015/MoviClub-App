package com.moviclub.app.core.domain

object GameRules {
    const val WALKING_MULTIPLIER = 1.0
    const val GYM_MULTIPLIER = 1.3
    const val RUNNING_MULTIPLIER = 1.6

    const val MINIMUM_WORKOUT_SECONDS = 5 * 60L
    const val DEBUG_MINIMUM_WORKOUT_SECONDS = 60L

    const val DEFAULT_WEEKLY_WORKOUTS_TARGET = 3
    const val DEFAULT_WEEKLY_POINTS_TARGET = 500
    const val WEEKLY_GOAL_BONUS_POINTS = 100

    const val XP_PER_LEVEL = 500L

    const val BRONZE_MAX_POINTS = 499
    const val SILVER_MIN_POINTS = 500
    const val SILVER_MAX_POINTS = 1499
    const val GOLD_MIN_POINTS = 1500
    const val GOLD_MAX_POINTS = 2999
    const val DIAMOND_MIN_POINTS = 3000

    val WEEKLY_WORKOUTS_PRESETS: List<Int> = listOf(2, 3, 4, 5, 6, 7)
    val WEEKLY_POINTS_PRESETS: List<Int> = listOf(300, 500, 800, 1000, 1500)

    const val DISPLAY_NAME_MIN_LENGTH = 2
    const val DISPLAY_NAME_MAX_LENGTH = 40
    const val USERNAME_MIN_LENGTH = 3
    const val USERNAME_MAX_LENGTH = 20
    val USERNAME_REGEX: Regex = Regex("^[a-z0-9_]{3,20}$")
}
