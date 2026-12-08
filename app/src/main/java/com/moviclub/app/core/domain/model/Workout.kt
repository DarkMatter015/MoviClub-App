package com.moviclub.app.core.domain.model

enum class WorkoutStatus {
    RECORDING,
    PAUSED,
    COMPLETED,
    DISCARDED;

    companion object {
        fun fromNameOrDefault(value: String?): WorkoutStatus =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: COMPLETED
    }
}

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
    val syncStatus: SyncStatus = SyncStatus.PENDING,
    val uid: String = "",
    val endedAt: Long? = null,
    val activeDurationSec: Long = durationSeconds,
    val steps: Int = 0,
    val maxIntensity: Float = averageIntensity.toFloat(),
    val intensitySamples: List<Float> = emptyList(),
    val routePolyline: String? = null,
    val modalityWeight: Double = modality.multiplier,
    val weeklyBonusAwarded: Int = 0,
    val monthKey: String = "",
    val weekKey: String = "",
    val status: WorkoutStatus = WorkoutStatus.COMPLETED,
    val syncAttempts: Int = 0,
    val lastSyncError: String? = null,
    val syncedAt: Long? = null,
    val caloriesKcal: Int = 0,
    val gymExercises: List<CompletedGymExercise> = emptyList()
) {
    val totalAwardedPoints: Int
        get() = points + weeklyBonusAwarded

    val canEditOrDelete: Boolean
        get() = syncStatus != SyncStatus.SYNCED

    val totalVolumeKg: Double
        get() = gymExercises.sumOf { it.totalVolumeKg }

    val completedSetsCount: Int
        get() = gymExercises.sumOf { it.completedSetsCount }
}
