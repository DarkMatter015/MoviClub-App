package com.moviclub.app.core.domain.model

import com.moviclub.app.core.domain.GameRules

/**
 * Modalidades esportivas suportadas pelo MoviClub.
 *
 * [multiplier] pondera os pontos da sessão e [usesLocation] controla se o rastreamento por GPS
 * e o cálculo de distância/pace devem ser ativados.
 */
enum class Modality(
    val displayName: String,
    val multiplier: Double,
    val usesLocation: Boolean
) {
    WALKING("Caminhada", GameRules.WALKING_MULTIPLIER, true),
    RUNNING("Corrida", GameRules.RUNNING_MULTIPLIER, true),
    GYM("Academia", GameRules.GYM_MULTIPLIER, false);

    companion object {
        fun fromNameOrDefault(value: String?): Modality =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: WALKING
    }
}
