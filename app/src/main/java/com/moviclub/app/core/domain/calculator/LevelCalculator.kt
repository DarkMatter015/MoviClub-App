package com.moviclub.app.core.domain.calculator

import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.ModalityProgress
import com.moviclub.app.core.domain.model.Workout

/**
 * Converte o XP de uma modalidade em nível.
 *
 * Nível 0 = nenhum treino concluído. O primeiro treino desbloqueia o Nível 1, e cada
 * [GameRules.XP_PER_LEVEL] pontos acumulados sobem mais um nível.
 */
object LevelCalculator {
    /** Retorna o nível da modalidade considerando 0 quando ainda não há treinos concluídos. */
    fun levelFor(xp: Long, workoutsCount: Int): Int {
        require(xp >= 0L) { "XP cannot be negative." }
        require(workoutsCount >= 0) { "Workouts count cannot be negative." }
        if (workoutsCount == 0) return 0
        return (xp / GameRules.XP_PER_LEVEL).toInt() + 1
    }

    /** Agrega XP, nível e progresso fracionário de uma [Modality] a partir do histórico de treinos. */
    fun progressFor(modality: Modality, workouts: List<Workout>): ModalityProgress {
        val modalityWorkouts = workouts.filter { it.modality == modality }
        val xp = modalityWorkouts.sumOf { it.points.toLong() }
        val level = levelFor(xp, modalityWorkouts.size)
        return ModalityProgress(
            modality = modality,
            xp = xp,
            level = level,
            xpIntoLevel = if (level == 0) 0L else xp % GameRules.XP_PER_LEVEL,
            xpForNextLevel = GameRules.XP_PER_LEVEL,
            workoutsCount = modalityWorkouts.size
        )
    }
}
