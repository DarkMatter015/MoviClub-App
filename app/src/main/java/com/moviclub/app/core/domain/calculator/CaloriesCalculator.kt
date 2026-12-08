package com.moviclub.app.core.domain.calculator

import com.moviclub.app.core.domain.model.Modality
import kotlin.math.roundToInt

/**
 * Estima o gasto calórico (kcal) por equivalente metabólico (MET) adaptado à modalidade,
 * ritmo/distância (nas externas) e volume de séries/carga concluídas (na Academia).
 */
object CaloriesCalculator {

    private const val REFERENCE_ATHLETE_WEIGHT_KG = 72.0

    fun estimate(
        modality: Modality,
        activeDurationSec: Long,
        distanceMeters: Double = 0.0,
        completedGymSets: Int = 0,
        totalGymVolumeKg: Double = 0.0
    ): Int {
        val safeSeconds = activeDurationSec.coerceAtLeast(0L)
        if (safeSeconds == 0L && completedGymSets <= 0) return 0
        val hours = safeSeconds / 3600.0
        val speedKmh = if (safeSeconds > 0L && modality.usesLocation) {
            (distanceMeters.coerceAtLeast(0.0) / 1000.0) / hours
        } else {
            0.0
        }

        return when (modality) {
            Modality.WALKING -> {
                val met = when {
                    speedKmh >= 6.0 -> 4.8
                    speedKmh >= 4.5 -> 3.9
                    else -> 3.4
                }
                (met * REFERENCE_ATHLETE_WEIGHT_KG * hours).roundToInt()
            }

            Modality.RUNNING -> {
                val met = when {
                    speedKmh >= 12.0 -> 11.8
                    speedKmh >= 9.5 -> 10.0
                    speedKmh >= 7.0 -> 8.5
                    else -> 7.8
                }
                val distanceBonus = (distanceMeters.coerceAtLeast(0.0) / 1000.0) * 12.0
                ((met * REFERENCE_ATHLETE_WEIGHT_KG * hours) + distanceBonus * 0.25).roundToInt()
            }

            Modality.GYM -> {
                val baseTimeKcal = 5.0 * REFERENCE_ATHLETE_WEIGHT_KG * hours
                val setBonusKcal = completedGymSets.coerceAtLeast(0) * 1.8
                val volumeBonusKcal = totalGymVolumeKg.coerceAtLeast(0.0) * 0.002
                (baseTimeKcal + setBonusKcal + volumeBonusKcal).roundToInt()
            }
        }.coerceAtLeast(0)
    }
}
