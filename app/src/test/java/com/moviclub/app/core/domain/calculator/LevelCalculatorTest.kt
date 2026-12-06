package com.moviclub.app.core.domain.calculator

import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.Workout
import org.junit.Assert.assertEquals
import org.junit.Test

class LevelCalculatorTest {
    @Test
    fun noWorkoutsMeansLevelZero() {
        assertEquals(0, LevelCalculator.levelFor(xp = 0L, workoutsCount = 0))
    }

    @Test
    fun firstWorkoutUnlocksLevelOne() {
        assertEquals(1, LevelCalculator.levelFor(xp = 120L, workoutsCount = 1))
    }

    @Test
    fun everyFiveHundredXpAddsOneLevel() {
        assertEquals(1, LevelCalculator.levelFor(xp = 499L, workoutsCount = 3))
        assertEquals(2, LevelCalculator.levelFor(xp = 500L, workoutsCount = 3))
        assertEquals(4, LevelCalculator.levelFor(xp = 1720L, workoutsCount = 9))
    }

    @Test
    fun progressOnlyCountsWorkoutsOfTheModality() {
        val workouts = listOf(
            workout("a", Modality.RUNNING, points = 400),
            workout("b", Modality.RUNNING, points = 250),
            workout("c", Modality.WALKING, points = 900)
        )

        val progress = LevelCalculator.progressFor(Modality.RUNNING, workouts)

        assertEquals(650L, progress.xp)
        assertEquals(2, progress.level)
        assertEquals(150L, progress.xpIntoLevel)
        assertEquals(2, progress.workoutsCount)
    }

    private fun workout(id: String, modality: Modality, points: Int) = Workout(
        id = id,
        modality = modality,
        durationSeconds = 1800L,
        distanceMeters = 0.0,
        averageIntensity = 1.0,
        points = points
    )
}
