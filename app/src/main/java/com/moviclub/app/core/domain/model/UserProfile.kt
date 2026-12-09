package com.moviclub.app.core.domain.model

/** Perfil consolidado do atleta usado na Home, Perfil, Ranking e cálculo de metas/ligas. */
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
    // O preenchimento do @username no onboarding é o critério canônico de cadastro completo.
    val isOnboardingCompleted: Boolean
        get() = username.isNotBlank()
}
