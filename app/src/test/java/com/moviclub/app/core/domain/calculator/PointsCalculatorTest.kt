package com.moviclub.app.core.domain.calculator

import com.moviclub.app.core.domain.model.Modality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PointsCalculatorTest {
    @Test
    fun gymWorkoutDoesNotScoreDistance() {
        val withoutDistance = PointsCalculator.calculate(
            modality = Modality.GYM,
            activeMinutes = 30.0,
            distanceKilometers = 0.0,
            averageIntensity = 2.0
        )
        val withDistance = PointsCalculator.calculate(
            modality = Modality.GYM,
            activeMinutes = 30.0,
            distanceKilometers = 12.0,
            averageIntensity = 2.0
        )

        assertEquals(403, withoutDistance)
        assertEquals(withoutDistance, withDistance)
    }

    @Test
    fun gymWorkoutAddsPointsForCompletedSetsAndVolume() {
        val base = PointsCalculator.calculate(
            modality = Modality.GYM,
            activeMinutes = 30.0,
            distanceKilometers = 0.0,
            averageIntensity = 1.5
        )
        val withHevySets = PointsCalculator.calculate(
            modality = Modality.GYM,
            activeMinutes = 30.0,
            distanceKilometers = 0.0,
            averageIntensity = 1.5,
            completedGymSets = 12,
            totalGymVolumeKg = 5_000.0
        )

        // 12 * 6 + 5000 / 250 = 72 + 20 = 92; 92 * 1.3 = ~120 pts bonus
        assertTrue(withHevySets > base + 100)
    }
}
