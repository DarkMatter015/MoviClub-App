package com.moviclub.app.core.domain.model

import com.moviclub.app.core.domain.GameRules

/**
 * Ligas competitivas mensais ordenadas por faixa de pontuação em [GameRules].
 *
 * A pontuação mensal é reiniciada a cada mês, mantendo o histórico consolidado por `monthKey`.
 */
enum class League(
    val displayName: String,
    val minPoints: Int,
    val maxPoints: Int?
) {
    BRONZE("Bronze", 0, GameRules.BRONZE_MAX_POINTS),
    SILVER("Prata", GameRules.SILVER_MIN_POINTS, GameRules.SILVER_MAX_POINTS),
    GOLD("Ouro", GameRules.GOLD_MIN_POINTS, GameRules.GOLD_MAX_POINTS),
    DIAMOND("Diamante", GameRules.DIAMOND_MIN_POINTS, null);

    companion object {
        fun fromPoints(points: Int): League = when {
            points >= GameRules.DIAMOND_MIN_POINTS -> DIAMOND
            points >= GameRules.GOLD_MIN_POINTS -> GOLD
            points >= GameRules.SILVER_MIN_POINTS -> SILVER
            else -> BRONZE
        }

        fun fromNameOrDefault(value: String?): League =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: BRONZE
    }
}
