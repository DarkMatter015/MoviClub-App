package com.moviclub.app.core.domain.model

import kotlinx.serialization.Serializable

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

@Serializable
data class GymSetEntry(
    val setNumber: Int,
    val weightKg: Double = 0.0,
    val reps: Int = 10,
    val isCompleted: Boolean = false,
    val previousWeightKg: Double? = null,
    val previousReps: Int? = null
) {
    val volumeKg: Double
        get() = if (isCompleted) (weightKg.coerceAtLeast(0.0) * reps.coerceAtLeast(0)) else 0.0
}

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

data class GymRoutine(
    val id: String,
    val uid: String,
    val name: String,
    val notes: String = "",
    val exercises: List<RoutineExerciseTemplate>,
    val lastPerformedAt: Long? = null,
    val updatedAt: Long = 0L
)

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
