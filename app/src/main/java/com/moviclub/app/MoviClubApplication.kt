package com.moviclub.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.moviclub.app.core.data.local.prefs.UserPreferencesDataStore
import com.moviclub.app.core.sync.LocalNotificationHelper
import com.moviclub.app.core.sync.NotificationScheduler
import com.moviclub.app.core.sync.SocialNotificationMonitor
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration as OsmConfiguration

@HiltAndroidApp
class MoviClubApplication : Application(), Configuration.Provider {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var notificationHelper: LocalNotificationHelper

    @Inject
    lateinit var notificationScheduler: NotificationScheduler

    @Inject
    lateinit var preferencesDataStore: UserPreferencesDataStore

    @Inject
    lateinit var socialNotificationMonitor: SocialNotificationMonitor

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        OsmConfiguration.getInstance().userAgentValue = BuildConfig.APPLICATION_ID
        notificationHelper.createNotificationChannels()
        socialNotificationMonitor.start()
        appScope.launch {
            val prefs = preferencesDataStore.userPreferences.first()
            notificationScheduler.syncDailyReminderSchedule(
                streakReminderEnabled = prefs.notifyStreakReminder,
                rankingAlertsEnabled = prefs.notifyRankingAlerts,
                reminderHour = prefs.streakReminderHour,
                reminderMinute = prefs.streakReminderMinute,
                replaceExisting = false
            )
            notificationScheduler.syncSocialNotificationsSchedule(prefs.notifySocialAlerts)
        }
        appScope.launch {
            preferencesDataStore.notifySocialAlerts
                .distinctUntilChanged()
                .collect { enabled ->
                    notificationScheduler.syncSocialNotificationsSchedule(enabled)
                }
        }
    }
}
