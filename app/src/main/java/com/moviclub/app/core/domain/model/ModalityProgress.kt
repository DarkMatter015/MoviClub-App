package com.moviclub.app.core.domain.model

data class ModalityProgress(
    val modality: Modality,
    val xp: Long = 0L,
    val level: Int = 1,
    val workoutsCount: Int = 0,
    val totalMinutes: Long = 0L,
    val totalDistanceMeters: Double = 0.0
)
