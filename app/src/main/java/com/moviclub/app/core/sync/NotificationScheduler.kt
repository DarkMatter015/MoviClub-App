package com.moviclub.app.core.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.moviclub.app.core.domain.GameRules
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Contrato para agendamento de lembretes diários locais e polling de notificações sociais. */
interface NotificationScheduler {
    fun syncDailyReminderSchedule(
        streakReminderEnabled: Boolean,
        rankingAlertsEnabled: Boolean,
        reminderHour: Int = GameRules.STREAK_REMINDER_TARGET_HOUR,
        reminderMinute: Int = 0,
        replaceExisting: Boolean = true
    )

    fun scheduleNextDayReminder(
        streakReminderEnabled: Boolean,
        rankingAlertsEnabled: Boolean,
        reminderHour: Int,
        reminderMinute: Int
    )

    fun cancelAllReminders()

    fun syncSocialNotificationsSchedule(enabled: Boolean) {}
}

/**
 * Agendador baseado em WorkManager para notificações locais:
 * - **Lembrete diário ([StreakReminderWorker])**: usa cadeia de `OneTimeWorkRequest` com
 *   `initialDelay` exato até `hour:minute` (em vez de `PeriodicWorkRequest`, que sofre drift de
 *   janela no Android), reagendando o dia seguinte ao término de cada execução.
 * - **Alertas sociais ([SocialNotificationsWorker])**: usa `PeriodicWorkRequest` de 15 minutos
 *   com `NetworkType.CONNECTED` como fallback de background para o [SocialNotificationMonitor].
 */
@Singleton
class WorkManagerNotificationScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context
) : NotificationScheduler {

    private val workManager: WorkManager
        get() = WorkManager.getInstance(context)

    override fun syncDailyReminderSchedule(
        streakReminderEnabled: Boolean,
        rankingAlertsEnabled: Boolean,
        reminderHour: Int,
        reminderMinute: Int,
        replaceExisting: Boolean
    ) {
        if (!streakReminderEnabled && !rankingAlertsEnabled) {
            cancelAllReminders()
            return
        }

        // Remove qualquer trabalho periódico legado antes de agendar o OneTimeWorkRequest exato.
        workManager.cancelUniqueWork(LEGACY_PERIODIC_WORK_NAME)

        val delayMillis = computeInitialDelayMillis(
            targetHour = reminderHour.coerceIn(0, 23),
            targetMinute = reminderMinute.coerceIn(0, 59),
            forceNextDay = false
        )

        enqueueOneTimeReminder(
            delayMillis = delayMillis,
            policy = if (replaceExisting) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP
        )
    }

    override fun scheduleNextDayReminder(
        streakReminderEnabled: Boolean,
        rankingAlertsEnabled: Boolean,
        reminderHour: Int,
        reminderMinute: Int
    ) {
        if (!streakReminderEnabled && !rankingAlertsEnabled) {
            cancelAllReminders()
            return
        }

        val delayMillis = computeInitialDelayMillis(
            targetHour = reminderHour.coerceIn(0, 23),
            targetMinute = reminderMinute.coerceIn(0, 59),
            forceNextDay = true
        )

        enqueueOneTimeReminder(
            delayMillis = delayMillis,
            policy = ExistingWorkPolicy.REPLACE
        )
    }

    override fun cancelAllReminders() {
        workManager.cancelUniqueWork(LEGACY_PERIODIC_WORK_NAME)
        workManager.cancelUniqueWork(UNIQUE_DAILY_REMINDER_WORK)
    }

    override fun syncSocialNotificationsSchedule(enabled: Boolean) {
        if (!enabled) {
            workManager.cancelUniqueWork(UNIQUE_SOCIAL_NOTIFICATIONS_WORK)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<SocialNotificationsWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_SOCIAL_NOTIFICATIONS_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    private fun enqueueOneTimeReminder(
        delayMillis: Long,
        policy: ExistingWorkPolicy
    ) {
        val request = OneTimeWorkRequestBuilder<StreakReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .build()

        workManager.enqueueUniqueWork(
            UNIQUE_DAILY_REMINDER_WORK,
            policy,
            request
        )
    }

    private fun computeInitialDelayMillis(
        targetHour: Int,
        targetMinute: Int,
        forceNextDay: Boolean,
        now: ZonedDateTime = ZonedDateTime.now()
    ): Long {
        var nextTrigger = now
            .withHour(targetHour)
            .withMinute(targetMinute)
            .withSecond(0)
            .withNano(0)
        if (forceNextDay || !nextTrigger.isAfter(now)) {
            nextTrigger = nextTrigger.plusDays(1)
        }
        return Duration.between(now, nextTrigger).toMillis().coerceAtLeast(1_000L)
    }

    private companion object {
        const val LEGACY_PERIODIC_WORK_NAME = "moviclub_daily_reminders"
        const val UNIQUE_DAILY_REMINDER_WORK = "moviclub_daily_reminder_once"
        const val UNIQUE_SOCIAL_NOTIFICATIONS_WORK = "moviclub_social_notifications_periodic"
    }
}
