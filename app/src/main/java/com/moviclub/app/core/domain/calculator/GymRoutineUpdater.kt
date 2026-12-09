package com.moviclub.app.core.domain.calculator

import com.moviclub.app.core.domain.model.CompletedGymExercise
import com.moviclub.app.core.domain.model.GymRoutine
import com.moviclub.app.core.domain.model.GymSetEntry
import com.moviclub.app.core.domain.model.RoutineExerciseTemplate

/**
 * Atualiza um template de ficha de academia ([GymRoutine]) com as cargas, repetições
 * e quantidades de séries registradas em uma sessão concluída.
 */
object GymRoutineUpdater {

    /**
     * Mescla os exercícios executados em uma sessão de academia dentro da ficha existente:
     * - Atualiza séries planejadas, carga-alvo e repetições-alvo dos exercícios já presentes na ficha.
     * - Anexa novos exercícios adicionados durante o treino (que tenham séries concluídas ou carga > 0).
     * - Atualiza [GymRoutine.lastPerformedAt] e [GymRoutine.updatedAt].
     */
    fun mergeWorkoutIntoRoutine(
        existing: GymRoutine,
        performedExercises: List<CompletedGymExercise>,
        performedAtMillis: Long
    ): GymRoutine {
        // Caso o mesmo exercício apareça duplicado na sessão, prioriza a entrada com maior progresso real.
        val performedById = performedExercises
            .groupBy { it.exerciseId }
            .mapValues { (_, matches) ->
                matches.maxByOrNull { ex ->
                    ex.completedSetsCount * 1_000 + ex.sets.count { it.weightKg > 0.0 } * 10 + ex.sets.size
                } ?: matches.first()
            }

        val existingIds = existing.exercises.map { it.exerciseId }.toSet()

        val updatedTemplates = existing.exercises.map { template ->
            val performed = performedById[template.exerciseId]
            if (performed == null) {
                template
            } else {
                val referenceSet = selectReferenceSet(performed.sets)
                template.copy(
                    plannedSets = performed.sets.size.coerceAtLeast(1),
                    targetWeightKg = (referenceSet?.weightKg ?: template.targetWeightKg).coerceAtLeast(0.0),
                    targetReps = (referenceSet?.reps ?: template.targetReps).coerceAtLeast(1)
                )
            }
        }

        val appendedTemplates = performedExercises
            .filter { it.exerciseId !in existingIds }
            .filter { performed ->
                performed.sets.any { it.isCompleted || it.weightKg > 0.0 }
            }
            .distinctBy { it.exerciseId }
            .map { performed ->
                val referenceSet = selectReferenceSet(performed.sets)
                RoutineExerciseTemplate(
                    exerciseId = performed.exerciseId,
                    name = performed.name,
                    primaryMuscle = performed.primaryMuscle,
                    equipment = performed.equipment,
                    imageUrl = performed.imageUrl,
                    plannedSets = performed.sets.size.coerceAtLeast(1),
                    targetReps = (referenceSet?.reps ?: DEFAULT_TARGET_REPS).coerceAtLeast(1),
                    targetWeightKg = (referenceSet?.weightKg ?: 0.0).coerceAtLeast(0.0)
                )
            }

        return existing.copy(
            exercises = updatedTemplates + appendedTemplates,
            lastPerformedAt = performedAtMillis,
            updatedAt = performedAtMillis
        )
    }

    // Escolhe a última série válida como referência de carga/reps para a próxima sessão (estilo Hevy),
    // priorizando séries marcadas como concluídas e com carga informada.
    private fun selectReferenceSet(sets: List<GymSetEntry>): GymSetEntry? {
        if (sets.isEmpty()) return null
        val completed = sets.filter { it.isCompleted }
        return completed.lastOrNull { it.weightKg > 0.0 }
            ?: completed.lastOrNull()
            ?: sets.lastOrNull { it.weightKg > 0.0 }
            ?: sets.lastOrNull()
    }

    private const val DEFAULT_TARGET_REPS = 10
}
