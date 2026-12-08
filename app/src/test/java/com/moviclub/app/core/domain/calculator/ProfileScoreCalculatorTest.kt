package com.moviclub.app.core.domain.calculator

import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.Workout
import com.moviclub.app.core.domain.model.WorkoutStatus
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileScoreCalculatorTest {

    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 7)

    @Test
    fun returnsZeroWhenNoWorkouts() {
        val breakdown = ProfileScoreCalculator.calculateBreakdown(
            workouts = emptyList(),
            today = today,
            zoneId = zone
        )

        assertEquals(0, breakdown.score)
        assertEquals(0, breakdown.activeDays30d)
        assertEquals(0.0, breakdown.avgPoints30d, 0.0001)
        assertEquals(0, breakdown.workoutsCount30d)
    }

    @Test
    fun ignoresNonCompletedAndOutOfWindowWorkouts() {
        val workouts = listOf(
            // Exactly 30 days before today (outside 30-day inclusive window [today-29..today])
            workoutOn(today.minusDays(30), points = 400),
            // Future date (excluded)
            workoutOn(today.plusDays(1), points = 400),
            // Non-completed statuses inside window (excluded)
            workoutOn(today, points = 300, status = WorkoutStatus.RECORDING),
            workoutOn(today, points = 300, status = WorkoutStatus.PAUSED),
            workoutOn(today, points = 300, status = WorkoutStatus.DISCARDED)
        )

        val score = ProfileScoreCalculator.calculate(workouts, today = today, zoneId = zone)
        assertEquals(0, score)
    }

    @Test
    fun includesBoundaryDay29DaysAgoAndToday() {
        val workouts = listOf(
            workoutOn(today.minusDays(29), points = 300),
            workoutOn(today, points = 300)
        )

        val breakdown = ProfileScoreCalculator.calculateBreakdown(
            workouts = workouts,
            today = today,
            zoneId = zone
        )

        // activeDays = 2 -> (2/16)*60 = 7.5
        // avgPoints = 300 -> (300/300)*40 = 40.0
        // total = 47.5 -> rounds to 48
        assertEquals(2, breakdown.activeDays30d)
        assertEquals(300.0, breakdown.avgPoints30d, 0.0001)
        assertEquals(48, breakdown.score)
    }

    @Test
    fun multipleWorkoutsOnSameDayCountAsSingleActiveDay() {
        val workouts = listOf(
            workoutOn(today, points = 150, id = "w1", hour = 7),
            workoutOn(today, points = 450, id = "w2", hour = 19)
        )

        val breakdown = ProfileScoreCalculator.calculateBreakdown(
            workouts = workouts,
            today = today,
            zoneId = zone
        )

        // activeDays = 1 -> (1/16)*60 = 3.75
        // avgPoints = 300 -> (300/300)*40 = 40.0
        // total = 43.75 -> rounds to 44
        assertEquals(1, breakdown.activeDays30d)
        assertEquals(2, breakdown.workoutsCount30d)
        assertEquals(300.0, breakdown.avgPoints30d, 0.0001)
        assertEquals(44, breakdown.score)
    }

    @Test
    fun capsScoreAtOneHundredWhenExceedingTargets() {
        val workouts = (0L until 20L).map { offset ->
            workoutOn(today.minusDays(offset), points = 600, id = "w$offset")
        }

        val breakdown = ProfileScoreCalculator.calculateBreakdown(
            workouts = workouts,
            today = today,
            zoneId = zone
        )

        assertEquals(20, breakdown.activeDays30d)
        assertEquals(60.0, breakdown.consistencyScore, 0.0001)
        assertEquals(40.0, breakdown.intensityScore, 0.0001)
        assertEquals(100, breakdown.score)
    }

    @Test
    fun computesMidRangeConsistencyAndIntensityAccurately() {
        val workouts = (0L until 8L).map { offset ->
            workoutOn(today.minusDays(offset), points = 150, id = "w$offset")
        }

        val breakdown = ProfileScoreCalculator.calculateBreakdown(
            workouts = workouts,
            today = today,
            zoneId = zone
        )

        // activeDays = 8 -> (8/16)*60 = 30.0
        // avgPoints = 150 -> (150/300)*40 = 20.0
        // total = 50
        assertEquals(30.0, breakdown.consistencyScore, 0.0001)
        assertEquals(20.0, breakdown.intensityScore, 0.0001)
        assertEquals(50, breakdown.score)
    }

    private fun workoutOn(
        date: LocalDate,
        points: Int,
        status: WorkoutStatus = WorkoutStatus.COMPLETED,
        id: String = "w_${date}_$points",
        hour: Int = 10
    ): Workout = Workout(
        id = id,
        modality = Modality.RUNNING,
        durationSeconds = 1_800L,
        distanceMeters = 4_000.0,
        averageIntensity = 2.5,
        startedAt = date.atTime(hour, 0).toInstant(zone).toEpochMilli(),
        points = points,
        status = status
    )
}
