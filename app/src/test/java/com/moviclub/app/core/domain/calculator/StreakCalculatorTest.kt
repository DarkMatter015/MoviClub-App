package com.moviclub.app.core.domain.calculator

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class StreakCalculatorTest {

    @Test
    fun `first workout starts streak at 1`() {
        val result = StreakCalculator.computeUpdatedStreak(
            currentStreak = 0,
            bestStreak = 0,
            lastWorkoutDate = null,
            workoutDate = LocalDate.of(2026, 12, 8)
        )
        assertEquals(1, result.currentStreak)
        assertEquals(1, result.bestStreak)
        assertEquals("2026-12-08", result.lastWorkoutDate)
    }

    @Test
    fun `consecutive day increments streak and updates bestStreak`() {
        val result = StreakCalculator.computeUpdatedStreak(
            currentStreak = 4,
            bestStreak = 4,
            lastWorkoutDate = "2026-12-07",
            workoutDate = LocalDate.of(2026, 12, 8)
        )
        assertEquals(5, result.currentStreak)
        assertEquals(5, result.bestStreak)
    }

    @Test
    fun `same day keeps existing streak without double counting`() {
        val result = StreakCalculator.computeUpdatedStreak(
            currentStreak = 3,
            bestStreak = 6,
            lastWorkoutDate = "2026-12-08",
            workoutDate = LocalDate.of(2026, 12, 8)
        )
        assertEquals(3, result.currentStreak)
        assertEquals(6, result.bestStreak)
    }

    @Test
    fun `gap of two or more days resets streak to 1 while preserving bestStreak`() {
        val result = StreakCalculator.computeUpdatedStreak(
            currentStreak = 5,
            bestStreak = 9,
            lastWorkoutDate = "2026-12-05",
            workoutDate = LocalDate.of(2026, 12, 8)
        )
        assertEquals(1, result.currentStreak)
        assertEquals(9, result.bestStreak)
    }
}
