package com.moviclub.app.core.domain.model

import kotlinx.serialization.Serializable

/** Modelos de domínio do catálogo de exercícios, registro de séries e fichas de academia. */

/** Exercício proveniente do catálogo estático/local usado na montagem de fichas e sessões. */
data class CatalogExercise(
    val id: String,
    val name: String,
    val primaryMuscles: List<String>,
    val secondaryMuscles: List<String>,
    val equipment: String?,
    val level: String?,
    val category: String?,
    val instructions: List<String>,
    val imageUrls: List<String>
) {
    val primaryMuscleDisplay: String
        get() = formatExerciseTag(primaryMuscles.firstOrNull() ?: "geral")

    val equipmentDisplay: String?
        get() = equipment?.takeIf { it.isNotBlank() }?.let(::formatExerciseTag)

    val thumbnailUrl: String?
        get() = imageUrls.firstOrNull()
}

/**
 * Série individual executada ou planejada em um exercício de musculação.
 *
 * Serializável em JSON para persistência local no Room junto à entidade do treino.
 */
@Serializable
data class GymSetEntry(
    val setNumber: Int,
    val weightKg: Double = 0.0,
    val reps: Int = 10,
    val isCompleted: Boolean = false,
    // Referência histórica (estilo Hevy) exibida como placeholder da sessão anterior.
    val previousWeightKg: Double? = null,
    val previousReps: Int? = null
) {
    // Somente séries marcadas como concluídas contribuem para o volume total (kg).
    val volumeKg: Double
        get() = if (isCompleted) (weightKg.coerceAtLeast(0.0) * reps.coerceAtLeast(0)) else 0.0
}

/** Exercício com suas séries executadas durante uma sessão de [Modality.GYM]. */
@Serializable
data class CompletedGymExercise(
    val exerciseId: String,
    val name: String,
    val primaryMuscle: String,
    val equipment: String? = null,
    val imageUrl: String? = null,
    val sets: List<GymSetEntry> = emptyList()
) {
    val completedSetsCount: Int
        get() = sets.count { it.isCompleted }

    val totalVolumeKg: Double
        get() = sets.sumOf { it.volumeKg }
}

/** Item planejado dentro de uma ficha reutilizável ([GymRoutine]). */
@Serializable
data class RoutineExerciseTemplate(
    val exerciseId: String,
    val name: String,
    val primaryMuscle: String,
    val equipment: String? = null,
    val imageUrl: String? = null,
    val plannedSets: Int = 3,
    val targetReps: Int = 10,
    val targetWeightKg: Double = 0.0
)

/** Ficha de treino de academia do usuário, atualizada progressivamente ao finalizar sessões. */
data class GymRoutine(
    val id: String,
    val uid: String,
    val name: String,
    val notes: String = "",
    val exercises: List<RoutineExerciseTemplate>,
    val lastPerformedAt: Long? = null,
    val updatedAt: Long = 0L
)

/** Formata tags técnicas do catálogo (ex.: "chest-press") em rótulo legível preservando preposições em minúsculo. */
fun formatExerciseTag(raw: String): String =
    raw.trim()
        .replace('-', ' ')
        .split(' ')
        .filter { it.isNotBlank() }
        .joinToString(" ") { word ->
            when (word.lowercase()) {
                "da", "das", "de", "do", "dos" -> word.lowercase()
                else -> word.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase() else ch.toString()
                }
            }
        }
