package com.moviclub.app.core.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.moviclub.app.MainActivity
import com.moviclub.app.R
import com.moviclub.app.core.domain.model.League
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalNotificationHelper @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    fun createNotificationChannels() {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val streakChannel = NotificationChannel(
            CHANNEL_STREAK_REMINDERS,
            "Lembretes de ofensiva",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Lembrete diário no horário configurado para manter sua sequência de treinos."
        }

        val rankingChannel = NotificationChannel(
            CHANNEL_RANKING_ALERTS,
            "Ligas e ranking",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Avisos locais de subida de liga, bônus semanal e encerramento do mês."
        }

        manager.createNotificationChannel(streakChannel)
        manager.createNotificationChannel(rankingChannel)
    }

    fun showStreakReminderNotification(effectiveStreak: Int) {
        if (!canPostNotifications()) return
        val title = if (effectiveStreak > 0) {
            "Mantenha sua ofensiva de $effectiveStreak dia(s)!"
        } else {
            "Hora de colocar o corpo em movimento!"
        }
        val body = if (effectiveStreak > 0) {
            "Você ainda não treinou hoje. Faça um treino rápido para não perder sua sequência no MoviClub."
        } else {
            "Registre um treino hoje para começar uma nova sequência e somar pontos no ranking."
        }
        postNotification(
            channelId = CHANNEL_STREAK_REMINDERS,
            notificationId = NOTIFICATION_ID_STREAK,
            title = title,
            body = body
        )
    }

    fun showLeaguePromotionNotification(newLeague: League) {
        if (!canPostNotifications()) return
        postNotification(
            channelId = CHANNEL_RANKING_ALERTS,
            notificationId = NOTIFICATION_ID_LEAGUE_PROMOTION,
            title = "Você subiu para a Liga ${newLeague.displayName}!",
            body = "Sua constância rendeu resultado. Confira sua nova posição no ranking mensal."
        )
    }

    fun showWeeklyGoalCompletedNotification(bonusPoints: Int) {
        if (!canPostNotifications()) return
        postNotification(
            channelId = CHANNEL_RANKING_ALERTS,
            notificationId = NOTIFICATION_ID_WEEKLY_GOAL,
            title = "Meta semanal concluída! +$bonusPoints pts",
            body = "Bônus semanal garantido no seu ranking mensal e grupos."
        )
    }

    fun showMonthClosingReminderNotification(daysRemaining: Int) {
        if (!canPostNotifications()) return
        val dayText = if (daysRemaining == 1) "último dia" else "últimos $daysRemaining dias"
        postNotification(
            channelId = CHANNEL_RANKING_ALERTS,
            notificationId = NOTIFICATION_ID_MONTH_CLOSING,
            title = "Reta final da temporada ($dayText)!",
            body = "O ciclo mensal do ranking está quase encerrando. Garanta seus pontos antes da virada."
        )
    }

    private fun postNotification(
        channelId: String,
        notificationId: Int,
        title: String,
        body: String
    ) {
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_moviclub_logo)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    private fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    companion object {
        const val CHANNEL_STREAK_REMINDERS = "moviclub_streak_reminders"
        const val CHANNEL_RANKING_ALERTS = "moviclub_ranking_alerts"

        private const val NOTIFICATION_ID_STREAK = 2001
        private const val NOTIFICATION_ID_LEAGUE_PROMOTION = 2002
        private const val NOTIFICATION_ID_WEEKLY_GOAL = 2003
        private const val NOTIFICATION_ID_MONTH_CLOSING = 2004
    }
}
