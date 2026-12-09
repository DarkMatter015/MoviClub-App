package com.moviclub.app.core.domain.calculator

import com.moviclub.app.core.domain.model.Modality
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Calcula os pontos de gamificação de uma sessão de treino.
 *
 * A pontuação combina tempo ativo, distância (apenas em modalidades com GPS), intensidade média
 * do acelerômetro e bônus de volume/séries na musculação, multiplicados pelo peso da modalidade.
 */
object PointsCalculator {

    // Tetos na academia para evitar distorção de pontos por séries excessivas ou cargas extremas.
    private const val MAX_SCORED_GYM_SETS = 35
    private const val MAX_GYM_VOLUME_BONUS = 40.0

    /** Sobrecarga de conveniência para modalidades sem métricas de musculação. */
    fun calculate(
        modality: Modality,
        activeMinutes: Double,
        distanceKilometers: Double,
        averageIntensity: Double
    ): Int = calculate(
        modality = modality,
        activeMinutes = activeMinutes,
        distanceKilometers = distanceKilometers,
        averageIntensity = averageIntensity,
        completedGymSets = 0,
        totalGymVolumeKg = 0.0
    )

    /** Cálculo completo de pontuação considerando também séries concluídas e volume em kg da academia. */
    fun calculate(
        modality: Modality,
        activeMinutes: Double,
        distanceKilometers: Double,
        averageIntensity: Double,
        completedGymSets: Int,
        totalGymVolumeKg: Double
    ): Int {
        require(activeMinutes >= 0.0) { "Active minutes cannot be negative." }
        require(distanceKilometers >= 0.0) { "Distance cannot be negative." }
        require(averageIntensity >= 0.0) { "Intensity cannot be negative." }

        // Ignora eventual distância residual em modalidades indoor como Academia.
        val scoredDistance = if (modality.usesLocation) distanceKilometers else 0.0
        val gymBonusRaw = if (modality == Modality.GYM && completedGymSets > 0) {
            val setsTerm = min(completedGymSets, MAX_SCORED_GYM_SETS) * 6.0
            val volumeTerm = min(totalGymVolumeKg.coerceAtLeast(0.0) / 250.0, MAX_GYM_VOLUME_BONUS)
            setsTerm + volumeTerm
        } else {
            0.0
        }

        return (
            (activeMinutes * 10 + scoredDistance * 25 + averageIntensity * 5 + gymBonusRaw) *
                modality.multiplier
            ).roundToInt()
    }
}
