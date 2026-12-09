package com.moviclub.app.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entidade Room com o snapshot local do perfil do usuário (tabela `user_profile`).
 *
 * Funciona como SSOT para a UI mesmo offline: estatísticas derivadas (streak, pontos do mês,
 * liga atual, `profile_score` e totais acumulados) são atualizadas imediatamente na finalização
 * do treino e posteriormente espelhadas no documento `users/{uid}` do Firestore.
 */
@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey
    @ColumnInfo(name = "uid")
    val uid: String,
    @ColumnInfo(name = "display_name")
    val displayName: String,
    @ColumnInfo(name = "username")
    val username: String,
    @ColumnInfo(name = "photo_url")
    val photoUrl: String?,
    @ColumnInfo(name = "profile_score")
    val profileScore: Int,
    @ColumnInfo(name = "current_streak")
    val currentStreak: Int,
    @ColumnInfo(name = "best_streak")
    val bestStreak: Int,
    @ColumnInfo(name = "last_workout_date")
    val lastWorkoutDate: String?,
    @ColumnInfo(name = "weekly_goal_type")
    val weeklyGoalType: String,
    @ColumnInfo(name = "weekly_goal_target")
    val weeklyGoalTarget: Int,
    @ColumnInfo(name = "last_weekly_bonus_week_key")
    val lastWeeklyBonusWeekKey: String?,
    @ColumnInfo(name = "current_month_key")
    val currentMonthKey: String,
    @ColumnInfo(name = "current_month_points")
    val currentMonthPoints: Int,
    @ColumnInfo(name = "current_league")
    val currentLeague: String,
    @ColumnInfo(name = "total_workouts")
    val totalWorkouts: Int,
    @ColumnInfo(name = "total_points")
    val totalPoints: Long,
    @ColumnInfo(name = "total_active_minutes")
    val totalActiveMinutes: Long,
    @ColumnInfo(name = "is_public_ranking")
    val isPublicRanking: Boolean,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)
