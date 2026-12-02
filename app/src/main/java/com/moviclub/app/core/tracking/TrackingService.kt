package com.moviclub.app.core.tracking

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.moviclub.app.core.data.WorkoutRepository
import com.moviclub.app.core.domain.model.GymExercise
import com.moviclub.app.core.domain.model.Modality
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Mantém o treino ativo em segundo plano (tela bloqueada) e salva o registro ao finalizar. */
class TrackingService : Service() {
    private var tracker: WorkoutTracker? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> tracker?.togglePause()
            ACTION_STOP -> finish()
            else -> if (tracker == null) intent?.getStringExtra(EXTRA_MODALITY)?.let { begin(Modality.valueOf(it)) }
        }
        return START_NOT_STICKY
    }

    private fun begin(modality: Modality) {
        NotificationManagerCompat.from(this).createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_LOW).setName("Treino ativo").build()
        )
        val open = PendingIntent.getActivity(this, 0, packageManager.getLaunchIntentForPackage(packageName), PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(applicationInfo.icon)
            .setContentTitle("Treino em andamento")
            .setContentText(modality.displayName)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        ServiceCompat.startForeground(
            this, 1, notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION or ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
        )
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "moviclub:workout").apply { acquire(4 * 60 * 60 * 1000L) }
        tracker = WorkoutTracker(this, modality, state).also { it.start() }
    }

    private fun finish() {
        tracker?.let { WorkoutRepository.save(it.stop()) }
        tracker = null
        state.value = TrackingState()
        stopSelf()
    }

    override fun onDestroy() {
        tracker?.stop()
        wakeLock?.takeIf { it.isHeld }?.release()
    }

    companion object {
        const val ACTION_PAUSE = "pause"
        const val ACTION_STOP = "stop"
        private const val EXTRA_MODALITY = "modality"
        private const val CHANNEL = "workout"

        val state = MutableStateFlow(TrackingState())

        fun start(context: Context, modality: Modality) = ContextCompat.startForegroundService(
            context, Intent(context, TrackingService::class.java).putExtra(EXTRA_MODALITY, modality.name)
        )

        /** Academia: pontos = (séries × repetições) / 10, somados entre os exercícios. */
        fun setExercises(list: List<GymExercise>) =
            state.update { it.copy(exercises = list, points = list.sumOf { e -> e.sets * e.reps } / 10) }

        fun send(context: Context, action: String) =
            context.startService(Intent(context, TrackingService::class.java).setAction(action))
    }
}