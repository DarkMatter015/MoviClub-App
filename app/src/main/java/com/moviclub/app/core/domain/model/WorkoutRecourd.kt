package com.moviclub.app.core.domain.model

data class WorkoutRecord(
    val id: String = "",
    val modality: String = "",
    val startedAt: Long = 0,
    val endedAt: Long = 0,
    val durationSeconds: Long = 0,
    val steps: Int = 0,
    val distanceKm: Double = 0.0,
    val points: Int = 0,
    val exercises: List<GymExercise> = emptyList()
)