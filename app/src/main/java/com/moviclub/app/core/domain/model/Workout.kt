package com.moviclub.app.core.domain.model

data class Workout(
    val id: String,
    val modality: Modality,
    val durationSeconds: Long,
    val distanceMeters: Double,
    val averageIntensity: Double,
    /** Epoch millis do início do treino. */
    val startedAt: Long = 0L,
    val description: String? = null,
    val points: Int = 0,
    val syncStatus: SyncStatus = SyncStatus.PENDING
)
