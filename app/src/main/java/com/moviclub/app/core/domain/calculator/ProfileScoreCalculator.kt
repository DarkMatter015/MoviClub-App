package com.moviclub.app.core.domain.calculator

import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.Workout
import com.moviclub.app.core.domain.model.WorkoutStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.min
import kotlin.math.roundToInt

/** Detalhamento dos componentes que formam a Nota do Perfil nos últimos 30 dias. */
data class ProfileScoreBreakdown(
    val score: Int,
    val activeDays30d: Int,
    val avgPoints30d: Double,
    val consistencyScore: Double,
    val intensityScore: Double,
    val workoutsCount30d: Int
)

/**
 * Calcula a Nota do Perfil (0 a 100) exclusivamente sobre treinos [WorkoutStatus.COMPLETED]
 * realizados nos últimos 30 dias corridos (incluindo hoje).
 */
object ProfileScoreCalculator {

    /** Retorna apenas a pontuação consolidada (0..100) da Nota do Perfil. */
    fun calculate(
        workouts: List<Workout>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Int = calculateBreakdown(
        workouts = workouts,
        today = today,
        zoneId = zoneId
    ).score

    /** Calcula a Nota do Perfil e seus subíndices de consistência e intensidade na janela móvel de 30 dias. */
    fun calculateBreakdown(
        workouts: List<Workout>,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ProfileScoreBreakdown {
        // Subtrai (WINDOW_DAYS - 1) para incluir o dia atual e fechar exatamente 30 dias corridos.
        val windowStartDate = today.minusDays(GameRules.PROFILE_SCORE_WINDOW_DAYS - 1L)

        val qualifying = workouts.mapNotNull { workout ->
            if (workout.status != WorkoutStatus.COMPLETED || workout.startedAt <= 0L) {
                return@mapNotNull null
            }
            val workoutDate = Instant.ofEpochMilli(workout.startedAt)
                .atZone(zoneId)
                .toLocalDate()
            if (workoutDate.isBefore(windowStartDate) || workoutDate.isAfter(today)) {
                return@mapNotNull null
            }
            workoutDate to workout.points.coerceAtLeast(0)
        }

        if (qualifying.isEmpty()) {
            return ProfileScoreBreakdown(
                score = GameRules.PROFILE_SCORE_MIN,
                activeDays30d = 0,
                avgPoints30d = 0.0,
                consistencyScore = 0.0,
                intensityScore = 0.0,
                workoutsCount30d = 0
            )
        }

        val activeDays30d = qualifying.map { it.first }.distinct().size
        val avgPoints30d = qualifying.map { it.second }.average()

        val consistencyScore = min(
            1.0,
            activeDays30d / GameRules.PROFILE_SCORE_TARGET_ACTIVE_DAYS
        ) * GameRules.PROFILE_SCORE_CONSISTENCY_WEIGHT

        val intensityScore = min(
            1.0,
            avgPoints30d / GameRules.PROFILE_SCORE_REFERENCE_AVG_POINTS
        ) * GameRules.PROFILE_SCORE_INTENSITY_WEIGHT

        val finalScore = (consistencyScore + intensityScore)
            .roundToInt()
            .coerceIn(GameRules.PROFILE_SCORE_MIN, GameRules.PROFILE_SCORE_MAX)

        return ProfileScoreBreakdown(
            score = finalScore,
            activeDays30d = activeDays30d,
            avgPoints30d = avgPoints30d,
            consistencyScore = consistencyScore,
            intensityScore = intensityScore,
            workoutsCount30d = qualifying.size
        )
    }
}
