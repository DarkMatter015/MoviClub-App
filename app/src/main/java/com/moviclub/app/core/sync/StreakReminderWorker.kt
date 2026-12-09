package com.moviclub.app.core.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.moviclub.app.core.data.local.dao.UserDao
import com.moviclub.app.core.data.local.prefs.UserPreferencesDataStore
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.util.DateTimeKeys
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.first

/**
 * Worker diário de lembrete de ofensiva e encerramento de temporada mensal.
 *
 * Opera 100% offline sobre [UserDao] + [UserPreferencesDataStore] e sempre reagenda o próximo
 * disparo no bloco `finally` via [NotificationScheduler.scheduleNextDayReminder].
 */
@HiltWorker
class StreakReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val firebaseAuth: FirebaseAuth,
    private val userDao: UserDao,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val notificationHelper: LocalNotificationHelper,
    private val notificationScheduler: NotificationScheduler
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = preferencesDataStore.userPreferences.first()
        if (!prefs.notifyStreakReminder && !prefs.notifyRankingAlerts) {
            return Result.success()
        }

        try {
            val uid = firebaseAuth.currentUser?.uid
                ?: preferencesDataStore.getActiveUid()
                ?: return Result.success()

            val profile = userDao.getProfile(uid) ?: return Result.success()
            val today = LocalDate.now()
            val todayKey = DateTimeKeys.todayLocalDateKey()

            if (prefs.notifyStreakReminder && profile.lastWorkoutDate != todayKey) {
                val effectiveStreak = DateTimeKeys.effectiveStreak(
                    currentStreak = profile.currentStreak,
                    lastWorkoutDate = profile.lastWorkoutDate
                )
                notificationHelper.showStreakReminderNotification(effectiveStreak)
            }

            if (prefs.notifyRankingAlerts) {
                val endOfMonth = YearMonth.from(today).atEndOfMonth()
                val daysRemaining = (ChronoUnit.DAYS.between(today, endOfMonth).toInt() + 1)
                    .coerceAtLeast(1)
                if (daysRemaining <= GameRules.MONTH_CLOSING_REMINDER_DAYS_REMAINING) {
                    notificationHelper.showMonthClosingReminderNotification(daysRemaining)
                }
            }
        } finally {
            notificationScheduler.scheduleNextDayReminder(
                streakReminderEnabled = prefs.notifyStreakReminder,
                rankingAlertsEnabled = prefs.notifyRankingAlerts,
                reminderHour = prefs.streakReminderHour,
                reminderMinute = prefs.streakReminderMinute
            )
        }

        return Result.success()
    }
}
