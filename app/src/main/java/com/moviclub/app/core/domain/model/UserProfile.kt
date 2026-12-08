package com.moviclub.app.core.domain.model

data class UserProfile(
    val uid: String,
    val displayName: String,
    val username: String,
    val photoUrl: String?,
    val profileScore: Int,
    val currentStreak: Int,
    val bestStreak: Int,
    val lastWorkoutDate: String?,
    val weeklyGoalType: WeeklyGoalType,
    val weeklyGoalTarget: Int,
    val lastWeeklyBonusWeekKey: String?,
    val currentMonthKey: String,
    val currentMonthPoints: Int,
    val currentLeague: League,
    val totalWorkouts: Int,
    val totalPoints: Long,
    val totalActiveMinutes: Long,
    val modalityProgress: Map<Modality, ModalityProgress>,
    val isPublicOnGlobalRanking: Boolean,
    val createdAt: Long
) {
    val isOnboardingCompleted: Boolean
        get() = username.isNotBlank()
}
