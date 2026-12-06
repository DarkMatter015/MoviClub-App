package com.moviclub.app.core.data.remote.dto

import com.google.firebase.Timestamp

data class UsernameLookupDto(
    val uid: String = "",
    val createdAt: Timestamp = Timestamp.now()
)

data class UserProfileDto(
    val uid: String = "",
    val displayName: String = "",
    val username: String = "",
    val photoUrl: String? = null,
    val profileScore: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val lastWorkoutDate: String? = null,
    val weeklyGoalType: String = "WORKOUTS_COUNT",
    val weeklyGoalTarget: Int = 3,
    val lastWeeklyBonusWeekKey: String? = null,
    val currentMonthKey: String = "",
    val currentMonthPoints: Int = 0,
    val currentLeague: String = "BRONZE",
    val totalWorkouts: Int = 0,
    val totalPoints: Long = 0L,
    val totalActiveMinutes: Long = 0L,
    val modalityStats: Map<String, ModalityStatsDto> = emptyMap(),
    @field:JvmField
    val isPublicOnGlobalRanking: Boolean = true,
    val createdAt: Timestamp = Timestamp.now(),
    val updatedAt: Timestamp = Timestamp.now()
)

data class ModalityStatsDto(
    val xp: Long = 0L,
    val level: Int = 0,
    val workoutsCount: Int = 0,
    val totalMinutes: Long = 0L,
    val totalDistanceMeters: Double = 0.0
)

data class UserMonthlyHistoryDto(
    val monthKey: String = "",
    val points: Int = 0,
    val workoutsCount: Int = 0,
    val finalLeague: String = "BRONZE",
    val activeMinutes: Long = 0L,
    val updatedAt: Timestamp = Timestamp.now()
)
