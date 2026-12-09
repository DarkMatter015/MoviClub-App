package com.moviclub.app.core.domain

/**
 * Fonte única da verdade para constantes de regras de negócio, gamificação e telemetria do MoviClub.
 */
object GameRules {
    // Multiplicadores de pontuação aplicados ao final da fórmula de pontos por modalidade.
    const val WALKING_MULTIPLIER = 1.0
    const val GYM_MULTIPLIER = 1.3
    const val RUNNING_MULTIPLIER = 1.6

    // Duração mínima para validar e pontuar um treino concluído (reduzida em builds de depuração).
    const val MINIMUM_WORKOUT_SECONDS = 5 * 60L
    const val DEBUG_MINIMUM_WORKOUT_SECONDS = 60L

    // Metas semanais padrão e bônus concedido uma única vez por semana ISO ao cumpri-las.
    const val DEFAULT_WEEKLY_WORKOUTS_TARGET = 3
    const val DEFAULT_WEEKLY_POINTS_TARGET = 500
    const val WEEKLY_GOAL_BONUS_POINTS = 100

    const val XP_PER_LEVEL = 500L

    // Faixas mensais de pontos para promoção automática de liga.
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

    // Profile Score (0..100 over the last 30 days)
    // Peso 60% consistência (dias ativos na janela) + 40% intensidade (média de pontos por sessão).
    const val PROFILE_SCORE_WINDOW_DAYS = 30L
    const val PROFILE_SCORE_TARGET_ACTIVE_DAYS = 16.0
    const val PROFILE_SCORE_REFERENCE_AVG_POINTS = 300.0
    const val PROFILE_SCORE_CONSISTENCY_WEIGHT = 60.0
    const val PROFILE_SCORE_INTENSITY_WEIGHT = 40.0
    const val PROFILE_SCORE_MIN = 0
    const val PROFILE_SCORE_MAX = 100

    // Sensors, GPS & Recording Checkpoints
    // Janela de agregação de intensidade (5s) e frequência de gravação de checkpoint no Room (20s).
    const val INTENSITY_WINDOW_SECONDS = 5L
    const val RECORDING_CHECKPOINT_SECONDS = 20L
    // Parâmetros do filtro passa-alta (remoção de gravidade), suavização exponencial e deadzone contra ruído.
    const val ACCELEROMETER_HIGH_PASS_ALPHA = 0.85f
    const val ACCELEROMETER_SMOOTHING_ALPHA = 0.25f
    const val ACCELEROMETER_AXIS_DEADZONE = 0.25f
    const val ACCELEROMETER_MAGNITUDE_DEADZONE = 0.35f
    const val ACCELEROMETER_MAX_DISPLAY_MAGNITUDE = 16.0f
    // Parâmetros de debounce e histerese para detecção de passos via acelerômetro (fallback).
    const val STEP_FALLBACK_MIN_INTERVAL_MS = 420L
    const val STEP_FALLBACK_HYSTERESIS_RATIO = 0.6f
    // Critérios de amostragem e filtragem anti-ruído/teleporte para pontos de GPS.
    const val GPS_UPDATE_INTERVAL_MS = 3_000L
    const val GPS_MIN_DISPLACEMENT_METERS = 8f
    const val GPS_MAX_ACCURACY_METERS = 30f
    const val GPS_MAX_SPEED_METERS_PER_SECOND = 12.0

    // Local Notifications
    const val STREAK_REMINDER_TARGET_HOUR = 19
    const val MONTH_CLOSING_REMINDER_DAYS_REMAINING = 2
}
