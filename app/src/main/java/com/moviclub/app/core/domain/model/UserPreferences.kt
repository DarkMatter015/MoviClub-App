package com.moviclub.app.core.domain.model

import com.moviclub.app.core.domain.GameRules

data class UserPreferences(
    val sensorSensitivity: SensorSensitivity = SensorSensitivity.STANDARD,
    val keepScreenOn: Boolean = true,
    val workoutFeedbackHaptics: Boolean = true,
    val notifyStreakReminder: Boolean = true,
    val streakReminderHour: Int = GameRules.STREAK_REMINDER_TARGET_HOUR,
    val streakReminderMinute: Int = 0,
    val notifyRankingAlerts: Boolean = true,
    val lastSocialSyncMillis: Long = 0L,
    val lastWorkoutSyncMillis: Long = 0L
)
