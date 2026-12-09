package com.moviclub.app.core.domain.model

import com.moviclub.app.core.domain.GameRules

enum class ThemeMode(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro"),
    DARK("Escuro");

    companion object {
        fun fromNameOrDefault(value: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: SYSTEM
    }
}

/** Preferências locais do usuário persistidas no DataStore (tema, sensores e notificações). */
data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val sensorSensitivity: SensorSensitivity = SensorSensitivity.STANDARD,
    val keepScreenOn: Boolean = true,
    val workoutFeedbackHaptics: Boolean = true,
    val notifyStreakReminder: Boolean = true,
    val streakReminderHour: Int = GameRules.STREAK_REMINDER_TARGET_HOUR,
    val streakReminderMinute: Int = 0,
    val notifyRankingAlerts: Boolean = true,
    val notifySocialAlerts: Boolean = true,
    val lastSocialSyncMillis: Long = 0L,
    val lastWorkoutSyncMillis: Long = 0L
)
