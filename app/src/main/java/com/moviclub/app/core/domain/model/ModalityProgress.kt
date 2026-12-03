package com.moviclub.app.core.domain.model

data class ModalityProgress(
    val modality: Modality,
    /** Pontos acumulados nessa modalidade. */
    val xp: Long,
    /** Nível atual; 0 enquanto nenhum treino foi concluído. */
    val level: Int,
    /** XP já acumulado dentro do nível atual. */
    val xpIntoLevel: Long,
    /** XP necessário para completar o nível atual. */
    val xpForNextLevel: Long,
    val workoutsCount: Int
) {
    val levelProgress: Float
        get() = if (xpForNextLevel <= 0L) 0f else (xpIntoLevel.toFloat() / xpForNextLevel).coerceIn(0f, 1f)
}
