package com.moviclub.app.core.domain.calculator

import java.time.LocalDate
import kotlin.math.max

/** Resultado do recálculo da ofensiva (streak) após concluir um treino. */
data class UpdatedStreak(
    val currentStreak: Int,
    val bestStreak: Int,
    val lastWorkoutDate: String
)

/**
 * Calcula a atualização de dias consecutivos de treino (ofensiva).
 */
object StreakCalculator {

    /**
     * Atualiza a ofensiva considerando a data do último treino registrado:
     * - Mesmo dia: preserva a ofensiva atual (mínimo 1).
     * - Dia anterior (`workoutDate - 1`): incrementa a sequência.
     * - Data futura (proteção contra relógio ajustado/sincronização fora de ordem): não regride.
     * - Lacuna maior que 1 dia ou histórico inválido: reinicia a contagem em 1.
     */
    fun computeUpdatedStreak(
        currentStreak: Int,
        bestStreak: Int,
        lastWorkoutDate: String?,
        workoutDate: LocalDate = LocalDate.now()
    ): UpdatedStreak {
        val workoutDateKey = workoutDate.toString()
        val parsedPrevious = lastWorkoutDate
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

        val nextStreak = when {
            parsedPrevious == null -> 1
            parsedPrevious == workoutDate -> max(1, currentStreak)
            parsedPrevious == workoutDate.minusDays(1) -> max(0, currentStreak) + 1
            parsedPrevious.isAfter(workoutDate) -> max(1, currentStreak)
            else -> 1
        }
        val nextBest = max(bestStreak.coerceAtLeast(0), nextStreak)
        val effectiveLastDate = if (parsedPrevious != null && parsedPrevious.isAfter(workoutDate)) {
            parsedPrevious.toString()
        } else {
            workoutDateKey
        }
        return UpdatedStreak(
            currentStreak = nextStreak,
            bestStreak = nextBest,
            lastWorkoutDate = effectiveLastDate
        )
    }
}
