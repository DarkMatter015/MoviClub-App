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

/**
 * Classe [Application] raiz do MoviClub.
 *
 * Responsável pelo bootstrap global do processo:
 * - Integra o WorkManager ao Hilt via [HiltWorkerFactory].
 * - Configura o User-Agent exigido pelos servidores de tiles do OSMDroid.
 * - Cria os canais de notificação (removendo canais legados duplicados em [LocalNotificationHelper]).
 * - Inicia o monitor de notificações sociais e sincroniza os agendamentos periódicos com as preferências.
 */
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

    // Fornece o HiltWorkerFactory para permitir injeção de dependências nos CoroutineWorkers.
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        // OSMDroid exige um User-Agent identificável para não receber HTTP 403 dos servidores de mapa.
        OsmConfiguration.getInstance().userAgentValue = BuildConfig.APPLICATION_ID
        // Garante criação dos canais atuais e deduplicação/remoção de canais antigos de treino.
        notificationHelper.createNotificationChannels()
        socialNotificationMonitor.start()
        // Sincroniza agendamentos iniciais sem substituir lembretes já ativos no WorkManager.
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
        // Reage continuamente a alterações na preferência de alertas sociais.
        appScope.launch {
            preferencesDataStore.notifySocialAlerts
                .distinctUntilChanged()
                .collect { enabled ->
                    notificationScheduler.syncSocialNotificationsSchedule(enabled)
                }
        }
    }
}
