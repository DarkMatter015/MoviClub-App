package com.moviclub.app.core.sync

import android.Manifest
import android.app.Notification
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

/**
 * Centraliza a criação dos canais de notificação e a exibição de alertas locais do MoviClub
 * (ofensiva, ligas, chat, reações no feed e pedidos de amizade).
 *
 * Verifica a permissão `POST_NOTIFICATIONS` no Android 13+ (API 33+) e embute alvos de
 * navegação via [SocialNotificationNavTarget] para deep-link direto ao tocar na notificação.
 */
@Singleton
class LocalNotificationHelper @Inject constructor(
    @param:ApplicationContext private val context: Context
) {

    fun createNotificationChannels() {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        deleteLegacyWorkoutChannels(manager)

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

        val workoutTrackingChannel = buildWorkoutTrackingChannel()

        manager.createNotificationChannel(streakChannel)
        manager.createNotificationChannel(rankingChannel)
        manager.createNotificationChannel(chatChannel)
        manager.createNotificationChannel(feedReactionsChannel)
        manager.createNotificationChannel(friendRequestsChannel)
        manager.createNotificationChannel(workoutTrackingChannel)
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
        const val CHANNEL_WORKOUT_TRACKING = "moviclub_workout_live_v3"

        private val LEGACY_CHANNEL_IDS = listOf(
            "moviclub_workout_tracking",
            "moviclub_workout_live_v2"
        )
        private val ACTIVE_CHANNEL_IDS = setOf(
            CHANNEL_STREAK_REMINDERS,
            CHANNEL_RANKING_ALERTS,
            CHANNEL_CHAT_MESSAGES,
            CHANNEL_FEED_REACTIONS,
            CHANNEL_FRIEND_REQUESTS,
            CHANNEL_WORKOUT_TRACKING
        )

        private const val NOTIFICATION_ID_STREAK = 2001
        private const val NOTIFICATION_ID_LEAGUE_PROMOTION = 2002
        private const val NOTIFICATION_ID_WEEKLY_GOAL = 2003
        private const val NOTIFICATION_ID_MONTH_CLOSING = 2004
        private const val NOTIFICATION_ID_CHAT_BASE = 30_000
        private const val NOTIFICATION_ID_FEED_BASE = 70_000
        private const val NOTIFICATION_ID_FRIEND_REQ_BASE = 110_000

        /**
         * Removes legacy and duplicate MoviClub notification channels so Android settings
         * display only the active canonical categories.
         */
        fun deleteLegacyWorkoutChannels(manager: NotificationManager) {
            LEGACY_CHANNEL_IDS.forEach { legacyId ->
                manager.deleteNotificationChannel(legacyId)
            }
            manager.notificationChannels
                .map { it.id }
                .filter { it.startsWith("moviclub_") && it !in ACTIVE_CHANNEL_IDS }
                .forEach { staleId ->
                    manager.deleteNotificationChannel(staleId)
                }
        }

        /**
         * Builds the canonical foreground workout notification channel.
         */
        fun buildWorkoutTrackingChannel(): NotificationChannel =
            NotificationChannel(
                CHANNEL_WORKOUT_TRACKING,
                "Treino ao vivo",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Exibe cronômetro em tempo real e controles de pausa durante o treino ativo."
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
    }
}
