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
}
