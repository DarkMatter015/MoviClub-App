package com.moviclub.app.core.domain.calculator

import com.moviclub.app.core.domain.model.CompletedGymExercise
import com.moviclub.app.core.domain.model.GymRoutine
import com.moviclub.app.core.domain.model.GymSetEntry
import com.moviclub.app.core.domain.model.RoutineExerciseTemplate
import org.junit.Assert.assertEquals
import org.junit.Test

class GymRoutineUpdaterTest {

    @Test
    fun mergeUpdatesExistingExerciseSetsWeightAndRepsFromCompletedSet() {
        val routine = GymRoutine(
            id = "r1",
            uid = "u1",
            name = "Treino A",
            exercises = listOf(
                RoutineExerciseTemplate(
                    exerciseId = "bench",
                    name = "Supino Reto",
                    primaryMuscle = "peito",
                    plannedSets = 3,
                    targetReps = 10,
                    targetWeightKg = 50.0
                )
            )
        )

        val performed = listOf(
            CompletedGymExercise(
                exerciseId = "bench",
                name = "Supino Reto",
                primaryMuscle = "peito",
                sets = listOf(
                    GymSetEntry(1, weightKg = 55.0, reps = 10, isCompleted = true),
                    GymSetEntry(2, weightKg = 60.0, reps = 8, isCompleted = true),
                    GymSetEntry(3, weightKg = 62.5, reps = 6, isCompleted = true),
                    GymSetEntry(4, weightKg = 0.0, reps = 10, isCompleted = false)
                )
            )
        )

        val updated = GymRoutineUpdater.mergeWorkoutIntoRoutine(
            existing = routine,
            performedExercises = performed,
            performedAtMillis = 999_000L
        )

        assertEquals(999_000L, updated.lastPerformedAt)
        assertEquals(999_000L, updated.updatedAt)
        assertEquals(1, updated.exercises.size)
        val bench = updated.exercises.first()
        assertEquals(4, bench.plannedSets)
        assertEquals(62.5, bench.targetWeightKg, 0.001)
        assertEquals(6, bench.targetReps)
    }

    @Test
    fun mergeRemembersEditedWeightWhenUserForgotToCheckSetComplete() {
        val routine = GymRoutine(
            id = "r1",
            uid = "u1",
            name = "Treino B",
            exercises = listOf(
                RoutineExerciseTemplate(
                    exerciseId = "squat",
                    name = "Agachamento",
                    primaryMuscle = "pernas",
                    plannedSets = 3,
                    targetReps = 10,
                    targetWeightKg = 40.0
                )
            )
        )

        val performed = listOf(
            CompletedGymExercise(
                exerciseId = "squat",
                name = "Agachamento",
                primaryMuscle = "pernas",
                sets = listOf(
                    GymSetEntry(1, weightKg = 70.0, reps = 12, isCompleted = false),
                    GymSetEntry(2, weightKg = 75.0, reps = 10, isCompleted = false)
                )
            )
        )

        val updated = GymRoutineUpdater.mergeWorkoutIntoRoutine(
            existing = routine,
            performedExercises = performed,
            performedAtMillis = 123_456L
        )

        val squat = updated.exercises.first()
        assertEquals(2, squat.plannedSets)
        assertEquals(75.0, squat.targetWeightKg, 0.001)
        assertEquals(10, squat.targetReps)
    }

    @Test
    fun mergeAppendsNewlyAddedCompletedExerciseAndIgnoresUntouchedNewExercise() {
        val routine = GymRoutine(
            id = "r1",
            uid = "u1",
            name = "Treino C",
            exercises = listOf(
                RoutineExerciseTemplate(
                    exerciseId = "row",
                    name = "Remada",
                    primaryMuscle = "costas",
                    plannedSets = 3,
                    targetReps = 10,
                    targetWeightKg = 45.0
                )
            )
        )

        val performed = listOf(
            CompletedGymExercise(
                exerciseId = "curl",
                name = "Rosca Direta",
                primaryMuscle = "bíceps",
                equipment = "barra",
                sets = listOf(
                    GymSetEntry(1, weightKg = 20.0, reps = 12, isCompleted = true),
                    GymSetEntry(2, weightKg = 22.5, reps = 10, isCompleted = true)
                )
            ),
            CompletedGymExercise(
                exerciseId = "plank",
                name = "Prancha",
                primaryMuscle = "abdômen",
                sets = listOf(
                    GymSetEntry(1, weightKg = 0.0, reps = 10, isCompleted = false)
                )
            )
        )

        val updated = GymRoutineUpdater.mergeWorkoutIntoRoutine(
            existing = routine,
            performedExercises = performed,
            performedAtMillis = 555_000L
        )

        assertEquals(2, updated.exercises.size)
        // Original unperformed exercise stays intact
        assertEquals("row", updated.exercises[0].exerciseId)
        assertEquals(45.0, updated.exercises[0].targetWeightKg, 0.001)
        // Newly completed exercise was appended; untouched 0kg/unchecked exercise was ignored
        val curl = updated.exercises[1]
        assertEquals("curl", curl.exerciseId)
        assertEquals(2, curl.plannedSets)
        assertEquals(22.5, curl.targetWeightKg, 0.001)
        assertEquals(10, curl.targetReps)
    }
}
