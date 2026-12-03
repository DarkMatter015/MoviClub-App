package com.moviclub.app.core.domain

object GameRules {
    const val WALKING_MULTIPLIER = 1.0
    const val GYM_MULTIPLIER = 1.3
    const val RUNNING_MULTIPLIER = 1.6

    const val MINIMUM_WORKOUT_SECONDS = 5 * 60L
    const val DEBUG_MINIMUM_WORKOUT_SECONDS = 60L

    /** XP (pontos acumulados na modalidade) necessário para cada nível. */
    const val XP_PER_LEVEL = 500L
}
