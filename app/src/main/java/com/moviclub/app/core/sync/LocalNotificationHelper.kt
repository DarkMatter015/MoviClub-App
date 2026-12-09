package com.moviclub.app.core.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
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

        val chatChannel = NotificationChannel(
            CHANNEL_CHAT_MESSAGES,
            "Mensagens de amigos",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alertas de novas mensagens recebidas no chat com amigos."
        }

        val feedReactionsChannel = NotificationChannel(
            CHANNEL_FEED_REACTIONS,
            "Reações no feed",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Avisos quando amigos reagem aos seus treinos publicados no feed."
        }

        val friendRequestsChannel = NotificationChannel(
            CHANNEL_FRIEND_REQUESTS,
            "Solicitações de amizade",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alertas de novas solicitações de amizade recebidas."
        }

        manager.createNotificationChannel(streakChannel)
        manager.createNotificationChannel(rankingChannel)
        manager.createNotificationChannel(chatChannel)
        manager.createNotificationChannel(feedReactionsChannel)
        manager.createNotificationChannel(friendRequestsChannel)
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

    fun showChatMessageNotification(
        friendUid: String,
        friendName: String,
        friendUsername: String,
        messageText: String
    ) {
        if (!canPostNotifications()) return
        val resolvedName = friendName.ifBlank { "Amigo MoviClub" }
        val title = if (friendUsername.isNotBlank()) {
            "$resolvedName (@$friendUsername)"
        } else {
            resolvedName
        }
        val body = messageText.ifBlank { "Enviou uma nova mensagem." }
        val notificationId = NOTIFICATION_ID_CHAT_BASE + (friendUid.hashCode() and 0x7FFF)
        postNotification(
            channelId = CHANNEL_CHAT_MESSAGES,
            notificationId = notificationId,
            title = title,
            body = body,
            priority = NotificationCompat.PRIORITY_HIGH,
            navTarget = SocialNotificationNavTarget.Chat(
                friendUid = friendUid,
                friendName = resolvedName,
                friendUsername = friendUsername
            )
        )
    }

    fun showFeedReactionNotification(
        postId: String,
        reactorEmoji: String,
        totalReactions: Int
    ) {
        if (!canPostNotifications()) return
        val safeEmoji = reactorEmoji.ifBlank { "🔥" }
        val body = if (totalReactions > 1) {
            "Seu treino no feed agora soma $totalReactions reações."
        } else {
            "Um amigo reagiu ao seu treino publicado no feed."
        }
        val notificationId = NOTIFICATION_ID_FEED_BASE + (postId.hashCode() and 0x7FFF)
        postNotification(
            channelId = CHANNEL_FEED_REACTIONS,
            notificationId = notificationId,
            title = "Nova reação no seu treino $safeEmoji",
            body = body,
            priority = NotificationCompat.PRIORITY_DEFAULT,
            navTarget = SocialNotificationNavTarget.Feed
        )
    }

    fun showFriendRequestNotification(
        requestId: String,
        fromDisplayName: String,
        fromUsername: String
    ) {
        if (!canPostNotifications()) return
        val name = fromDisplayName.ifBlank { "Um atleta" }
        val handle = if (fromUsername.isNotBlank()) " (@$fromUsername)" else ""
        val notificationId = NOTIFICATION_ID_FRIEND_REQ_BASE + (requestId.hashCode() and 0x7FFF)
        postNotification(
            channelId = CHANNEL_FRIEND_REQUESTS,
            notificationId = notificationId,
            title = "Nova solicitação de amizade",
            body = "$name$handle quer se conectar com você no MoviClub.",
            priority = NotificationCompat.PRIORITY_HIGH,
            navTarget = SocialNotificationNavTarget.Friends
        )
    }

    private fun postNotification(
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        priority: Int = NotificationCompat.PRIORITY_DEFAULT,
        navTarget: SocialNotificationNavTarget? = null
    ) {
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            action = "com.moviclub.app.ACTION_NOTIFICATION_$notificationId"
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (navTarget != null) {
                SocialNotificationNavTarget.writeToIntent(this, navTarget)
            }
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
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }

    fun canPostPromotedLiveUpdates(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return false
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return runCatching { manager.canPostPromotedNotifications() }.getOrDefault(false)
    }

    fun createLiveUpdatesSettingsIntent(): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
            return Intent(Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            }
        }
        return Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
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
        const val CHANNEL_CHAT_MESSAGES = "moviclub_chat_messages"
        const val CHANNEL_FEED_REACTIONS = "moviclub_feed_reactions"
        const val CHANNEL_FRIEND_REQUESTS = "moviclub_friend_requests"

        private const val NOTIFICATION_ID_STREAK = 2001
        private const val NOTIFICATION_ID_LEAGUE_PROMOTION = 2002
        private const val NOTIFICATION_ID_WEEKLY_GOAL = 2003
        private const val NOTIFICATION_ID_MONTH_CLOSING = 2004
        private const val NOTIFICATION_ID_CHAT_BASE = 30_000
        private const val NOTIFICATION_ID_FEED_BASE = 70_000
        private const val NOTIFICATION_ID_FRIEND_REQ_BASE = 110_000
    }
}
