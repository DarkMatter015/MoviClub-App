package com.moviclub.app.core.data.remote.dto

import com.google.firebase.Timestamp

data class WorkoutDto(
    val id: String = "",
    val uid: String = "",
    val userDisplayName: String = "",
    val modality: String = "WALKING",
    val description: String = "",
    val startedAt: Timestamp = Timestamp.now(),
    val endedAt: Timestamp = Timestamp.now(),
    val durationSec: Long = 0L,
    val activeDurationSec: Long = 0L,
    val distanceMeters: Double = 0.0,
    val steps: Int = 0,
    val avgIntensity: Double = 0.0,
    val maxIntensity: Double = 0.0,
    val intensitySamples: List<Double> = emptyList(),
    val routePolyline: String? = null,
    val modalityWeight: Double = 1.0,
    val points: Int = 0,
    val weeklyBonusAwarded: Int = 0,
    val monthKey: String = "",
    val weekKey: String = "",
    val caloriesKcal: Int = 0,
    val totalVolumeKg: Double = 0.0,
    val gymExercisesJson: String = "",
    val createdAt: Timestamp = Timestamp.now()
)
