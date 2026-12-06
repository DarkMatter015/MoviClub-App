package com.moviclub.app.core.domain.model

import com.moviclub.app.core.domain.GameRules

data class ModalityProgress(
    val modality: Modality,
    /** Pontos acumulados nessa modalidade. */
    val xp: Long = 0L,
    /** Nível atual; 0 enquanto nenhum treino foi concluído. */
    val level: Int = 0,
    /** XP já acumulado dentro do nível atual. */
    val xpIntoLevel: Long = 0L,
    /** XP necessário para completar o nível atual. */
    val xpForNextLevel: Long = GameRules.XP_PER_LEVEL,
    val workoutsCount: Int = 0,
    val totalMinutes: Long = 0L,
    val totalDistanceMeters: Double = 0.0
) {
    val levelProgress: Float
        get() = if (xpForNextLevel <= 0L) 0f else (xpIntoLevel.toFloat() / xpForNextLevel).coerceIn(0f, 1f)
}
