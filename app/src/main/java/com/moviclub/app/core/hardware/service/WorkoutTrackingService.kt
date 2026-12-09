package com.moviclub.app.core.hardware.service

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.moviclub.app.MainActivity
import com.moviclub.app.R
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.hardware.ActiveWorkoutSession
import com.moviclub.app.core.hardware.WorkoutSessionManager
import com.moviclub.app.core.sync.LocalNotificationHelper
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Foreground Service responsável por manter a coleta de sensores/GPS viva em segundo plano
 * durante um treino ativo e exibir a notificação persistente (promovida como Live Update no Android 16).
 */
@AndroidEntryPoint
class WorkoutTrackingService : Service() {

    @Inject
    lateinit var workoutSessionManager: WorkoutSessionManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var sessionObserverJob: Job? = null
    private var orphanTimeoutJob: Job? = null
    private var isForegroundStarted = false
    private var hasObservedActiveSession = false
    private var lastNotifiedStateKey: String? = null

    override fun onCreate() {
        super.onCreate()
        createTrackingNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTrackingService()
                return START_NOT_STICKY
            }

            ACTION_TOGGLE_PAUSE -> {
                ensureForegroundStarted(workoutSessionManager.session.value)
                workoutSessionManager.togglePause()
                startObservingSession()
                return START_STICKY
            }

            else -> {
                ensureForegroundStarted(workoutSessionManager.session.value)
                startObservingSession()
                return START_STICKY
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        sessionObserverJob?.cancel()
        orphanTimeoutJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startObservingSession() {
        if (sessionObserverJob?.isActive == true) return
        sessionObserverJob = serviceScope.launch {
            // Evita encerramento imediato se o serviço iniciar milissegundos antes de `startSession` emitir.
            workoutSessionManager.session.collectLatest { session ->
                if (session != null) {
                    hasObservedActiveSession = true
                    orphanTimeoutJob?.cancel()
                    orphanTimeoutJob = null
                    updateNotification(session)
                } else if (hasObservedActiveSession) {
                    stopTrackingService()
                } else {
                    scheduleOrphanStopIfNeeded()
                }
            }
        }
    }

    private fun scheduleOrphanStopIfNeeded() {
        if (orphanTimeoutJob?.isActive == true) return
        orphanTimeoutJob = serviceScope.launch {
            delay(ORPHAN_START_TIMEOUT_MS)
            if (!hasObservedActiveSession && workoutSessionManager.session.value == null) {
                stopTrackingService()
            }
        }
    }

    // Garante chamada imediata a startForeground para cumprir o contrato de tempo do Android,
    // com fallback sem tipo explícito caso alguma permissão tenha sido revogada em runtime.
    private fun ensureForegroundStarted(session: ActiveWorkoutSession?) {
        val notification = buildNotification(session)
        val foregroundType = resolveForegroundServiceType(session?.modality)
        if (!isForegroundStarted) {
            runCatching {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    foregroundType
                )
                isForegroundStarted = true
            }.onFailure {
                // Fallback without typed mask if permissions were revoked mid-session
                runCatching {
                    startForeground(NOTIFICATION_ID, notification)
                    isForegroundStarted = true
                }
            }
        } else {
            val manager = getSystemService(NotificationManager::class.java)
            manager?.notify(NOTIFICATION_ID, notification)
        }
    }

    // Deduplica chamadas ao NotificationManager quando os valores visíveis não mudaram
    // (ex.: distância varia < 10m e mesmo segundo), evitando throttling do sistema.
    private fun updateNotification(session: ActiveWorkoutSession) {
        val stateKey = buildNotificationStateKey(session)
        if (!isForegroundStarted) {
            ensureForegroundStarted(session)
            lastNotifiedStateKey = stateKey
            return
        }
        if (stateKey == lastNotifiedStateKey) {
            return
        }
        lastNotifiedStateKey = stateKey
        val manager = getSystemService(NotificationManager::class.java) ?: return
        manager.notify(NOTIFICATION_ID, buildNotification(session))
    }

    private fun buildNotificationStateKey(session: ActiveWorkoutSession): String {
        val distanceBucket = (session.distanceMeters / 10.0).toInt()
        return "${session.modality.name}:${session.isPaused}:${session.activeDurationSec}:${session.completedSetsCount}:${session.estimatedPoints}:${session.steps}:$distanceBucket"
    }

    private fun stopTrackingService() {
        sessionObserverJob?.cancel()
        orphanTimeoutJob?.cancel()
        if (isForegroundStarted) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            isForegroundStarted = false
        }
        stopSelf()
    }

    /**
     * Resolve dinamicamente a máscara de ForegroundServiceType conforme modalidade, SDK e
     * permissões efetivamente concedidas no momento do start (obrigatório no Android 14+).
     */
    private fun resolveForegroundServiceType(modality: Modality?): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return 0
        }
        var type = 0
        val hasLocationPermission = hasPermission(Manifest.permission.ACCESS_FINE_LOCATION) ||
            hasPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
        val hasActivityPermission = hasPermission(Manifest.permission.ACTIVITY_RECOGNITION)

        if (modality != Modality.GYM && hasLocationPermission) {
            type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && hasActivityPermission) {
            type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && type == 0) {
            type = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        }
        return type
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun buildNotification(session: ActiveWorkoutSession?): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            REQUEST_CODE_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val togglePausePendingIntent = PendingIntent.getService(
            this,
            REQUEST_CODE_TOGGLE_PAUSE,
            togglePauseIntent(this),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val formattedTime = formatElapsedTimer(session?.activeDurationSec ?: 0L)
        val activityLabel = when {
            session == null -> "Treino"
            session.modality == Modality.GYM && !session.routineName.isNullOrBlank() ->
                ellipsizeLabel(session.routineName, maxChars = 18)
            else -> ellipsizeLabel(session.modality.displayName, maxChars = 18)
        }

        val title = when {
            session == null -> "Preparando treino…"
            session.isPaused -> "PAUSADO • $formattedTime"
            else -> "$formattedTime • $activityLabel"
        }

        val body = when {
            session == null -> "Iniciando sessão do MoviClub"
            session.modality == Modality.GYM -> {
                val totalSets = session.gymExercises.sumOf { it.sets.size }
                val setsText = if (totalSets > 0) {
                    "${session.completedSetsCount}/$totalSets séries"
                } else {
                    "${session.completedSetsCount} séries"
                }
                val volText = if (session.totalVolumeKg > 0.0) {
                    " • ${String.format(Locale.US, "%.0f", session.totalVolumeKg)} kg"
                } else {
                    ""
                }
                "$setsText$volText • +${session.estimatedPoints} pts"
            }

            session.modality == Modality.RUNNING -> {
                val km = String.format(Locale.US, "%.2f km", session.distanceMeters / 1000.0)
                val pace = session.averagePaceSecPerKm?.let { sec ->
                    String.format(Locale.US, "%d:%02d/km", sec / 60, sec % 60)
                } ?: "--:--/km"
                "$km • $pace • +${session.estimatedPoints} pts"
            }

            else -> {
                val km = String.format(Locale.US, "%.2f km", session.distanceMeters / 1000.0)
                "$km • ${session.steps} passos • +${session.estimatedPoints} pts"
            }
        }

        val actionLabel = if (session?.isPaused == true) "Retomar" else "Pausar"
        val actionIcon = if (session?.isPaused == true) {
            android.R.drawable.ic_media_play
        } else {
            android.R.drawable.ic_media_pause
        }

        val accentColor = ContextCompat.getColor(this, R.color.competition_orange)
        val shortChipText = when {
            session == null -> "TREINO"
            session.isPaused -> "PAUSA"
            else -> formattedTime.take(7)
        }

        // Android 16 Live Update (standard style): ongoing + requestPromotedOngoing + title,
        // no custom RemoteViews, not colorized, not a group summary.
        // Mantém estilo padrão + setShortCriticalText para promoção na barra de status/AOD no Android 16+.
        return NotificationCompat.Builder(this, LocalNotificationHelper.CHANNEL_WORKOUT_TRACKING)
            .setSmallIcon(R.drawable.ic_moviclub_logo)
            .setColor(accentColor)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setUsesChronometer(false)
            .setRequestPromotedOngoing(true)
            .setShortCriticalText(shortChipText)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(actionIcon, actionLabel, togglePausePendingIntent)
            .addAction(android.R.drawable.ic_menu_view, "Abrir", contentPendingIntent)
            .build()
    }

    private fun ellipsizeLabel(raw: String, maxChars: Int): String {
        val clean = raw.trim().replace('\n', ' ')
        return if (clean.length <= maxChars) {
            clean
        } else {
            clean.take((maxChars - 1).coerceAtLeast(1)).trimEnd() + "…"
        }
    }

    private fun createTrackingNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        LocalNotificationHelper.deleteLegacyWorkoutChannels(manager)
        manager.createNotificationChannel(LocalNotificationHelper.buildWorkoutTrackingChannel())
    }

    private fun formatElapsedTimer(totalSeconds: Long): String {
        val safe = totalSeconds.coerceAtLeast(0L)
        val hours = safe / 3600L
        val minutes = (safe % 3600L) / 60L
        val seconds = safe % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    companion object {
        const val ACTION_START = "com.moviclub.app.action.WORKOUT_START"
        const val ACTION_TOGGLE_PAUSE = "com.moviclub.app.action.WORKOUT_TOGGLE_PAUSE"
        const val ACTION_STOP = "com.moviclub.app.action.WORKOUT_STOP"

        private const val NOTIFICATION_ID = 1001
        private const val REQUEST_CODE_OPEN_APP = 101
        private const val REQUEST_CODE_TOGGLE_PAUSE = 102
        private const val ORPHAN_START_TIMEOUT_MS = 5_000L

        fun startIntent(context: Context): Intent =
            Intent(context, WorkoutTrackingService::class.java).apply {
                action = ACTION_START
            }

        fun togglePauseIntent(context: Context): Intent =
            Intent(context, WorkoutTrackingService::class.java).apply {
                action = ACTION_TOGGLE_PAUSE
            }

        fun stopIntent(context: Context): Intent =
            Intent(context, WorkoutTrackingService::class.java).apply {
                action = ACTION_STOP
            }

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, startIntent(context))
        }

        fun stop(context: Context) {
            context.startService(stopIntent(context))
        }
    }
}
