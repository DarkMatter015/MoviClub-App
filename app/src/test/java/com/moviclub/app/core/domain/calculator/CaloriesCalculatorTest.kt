package com.moviclub.app.core.domain.calculator

import com.moviclub.app.core.domain.model.Modality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CaloriesCalculatorTest {

    @Test
    fun `walking and running calories scale with duration and speed`() {
        val walkKcal = CaloriesCalculator.estimate(
            modality = Modality.WALKING,
            activeDurationSec = 30 * 60L,
            distanceMeters = 2_500.0
        )
        val runKcal = CaloriesCalculator.estimate(
            modality = Modality.RUNNING,
            activeDurationSec = 30 * 60L,
            distanceMeters = 5_200.0
        )

        assertTrue(walkKcal in 100..200)
        assertTrue(runKcal > walkKcal)
        assertTrue(runKcal in 320..480)
    }

    @Test
    fun `gym calories include active time plus completed sets and volume`() {
        val baseTimeOnly = CaloriesCalculator.estimate(
            modality = Modality.GYM,
            activeDurationSec = 40 * 60L,
            completedGymSets = 0,
            totalGymVolumeKg = 0.0
        )
        val withSetsAndVolume = CaloriesCalculator.estimate(
            modality = Modality.GYM,
            activeDurationSec = 40 * 60L,
            completedGymSets = 16,
            totalGymVolumeKg = 8_000.0
        )

        assertTrue(baseTimeOnly > 200)
        assertTrue(withSetsAndVolume > baseTimeOnly + 35)
    }

    @Test
    fun `zero duration and zero sets returns zero calories`() {
        assertEquals(
            0,
            CaloriesCalculator.estimate(Modality.RUNNING, activeDurationSec = 0L)
        )
    }
}
