package com.moviclub.app.core.data.local.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.SensorSensitivity
import com.moviclub.app.core.domain.model.ThemeMode
import com.moviclub.app.core.domain.model.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "moviclub_preferences"
)

/**
 * Repositório de preferências leves baseado em Jetpack Preferences DataStore (`moviclub_preferences`).
 *
 * Centraliza quatro grupos de chaves:
 * - **Âncora de sessão**: `active_uid`, usada pelos fluxos reativos do Room quando o SDK do
 *   FirebaseAuth ainda está restaurando o estado ou em execuções offline.
 * - **Preferências de aparelho/UX**: tema, sensibilidade de sensores, tela ativa, haptics e alertas.
 * - **Marcadores de sincronização**: `last_social_sync_millis` e `last_workout_sync_millis`.
 * - **Deduplicação de notificações**: `last_notified_chat_at`, `last_notified_friend_req_at` e
 *   `seen_post_reactions_json`, compartilhados entre [SocialNotificationMonitor] (tempo real) e
 *   [SocialNotificationsWorker] (polling periódico).
 */
@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dataStore: DataStore<Preferences> = context.userPreferencesDataStore

    val activeUid: Flow<String?> = dataStore.data.map { prefs -> prefs[ACTIVE_UID] }

    val sensorSensitivity: Flow<String> = dataStore.data.map { prefs ->
        prefs[SENSOR_SENSITIVITY] ?: DEFAULT_SENSOR_SENSITIVITY
    }

    val keepScreenOn: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEEP_SCREEN_ON] ?: true
    }

    val workoutFeedbackHaptics: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[WORKOUT_FEEDBACK_HAPTICS] ?: true
    }

    val notifyStreakReminder: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[NOTIFY_STREAK_REMINDER] ?: true
    }

    val notifyRankingAlerts: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[NOTIFY_RANKING_ALERTS] ?: true
    }

    val themeMode: Flow<ThemeMode> = dataStore.data.map { prefs ->
        ThemeMode.fromNameOrDefault(prefs[THEME_MODE])
    }

    val notifySocialAlerts: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[NOTIFY_SOCIAL_ALERTS] ?: true
    }

    val lastSocialSyncMillis: Flow<Long> = dataStore.data.map { prefs ->
        prefs[LAST_SOCIAL_SYNC_MILLIS] ?: 0L
    }

    val lastWorkoutSyncMillis: Flow<Long> = dataStore.data.map { prefs ->
        prefs[LAST_WORKOUT_SYNC_MILLIS] ?: 0L
    }

    val userPreferences: Flow<UserPreferences> = dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = ThemeMode.fromNameOrDefault(prefs[THEME_MODE]),
            sensorSensitivity = SensorSensitivity.fromNameOrDefault(prefs[SENSOR_SENSITIVITY]),
            keepScreenOn = prefs[KEEP_SCREEN_ON] ?: true,
            workoutFeedbackHaptics = prefs[WORKOUT_FEEDBACK_HAPTICS] ?: true,
            notifyStreakReminder = prefs[NOTIFY_STREAK_REMINDER] ?: true,
            streakReminderHour = (prefs[STREAK_REMINDER_HOUR] ?: GameRules.STREAK_REMINDER_TARGET_HOUR)
                .coerceIn(0, 23),
            streakReminderMinute = (prefs[STREAK_REMINDER_MINUTE] ?: 0)
                .coerceIn(0, 59),
            notifyRankingAlerts = prefs[NOTIFY_RANKING_ALERTS] ?: true,
            notifySocialAlerts = prefs[NOTIFY_SOCIAL_ALERTS] ?: true,
            lastSocialSyncMillis = prefs[LAST_SOCIAL_SYNC_MILLIS] ?: 0L,
            lastWorkoutSyncMillis = prefs[LAST_WORKOUT_SYNC_MILLIS] ?: 0L
        )
    }

    suspend fun getActiveUid(): String? = activeUid.first()

    suspend fun setActiveUid(uid: String?) {
        dataStore.edit { prefs ->
            if (uid.isNullOrBlank()) {
                prefs.remove(ACTIVE_UID)
            } else {
                prefs[ACTIVE_UID] = uid
            }
        }
    }

    suspend fun setSensorSensitivity(sensitivity: String) {
        dataStore.edit { prefs ->
            prefs[SENSOR_SENSITIVITY] = sensitivity
        }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEEP_SCREEN_ON] = enabled
        }
    }

    suspend fun setWorkoutFeedbackHaptics(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[WORKOUT_FEEDBACK_HAPTICS] = enabled
        }
    }

    suspend fun setNotifyStreakReminder(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[NOTIFY_STREAK_REMINDER] = enabled
        }
    }

    suspend fun setStreakReminderTime(hour: Int, minute: Int) {
        dataStore.edit { prefs ->
            prefs[STREAK_REMINDER_HOUR] = hour.coerceIn(0, 23)
            prefs[STREAK_REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setNotifyRankingAlerts(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[NOTIFY_RANKING_ALERTS] = enabled
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[THEME_MODE] = mode.name
        }
    }

    suspend fun setNotifySocialAlerts(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[NOTIFY_SOCIAL_ALERTS] = enabled
        }
    }

    suspend fun getLastNotifiedChatAt(): Long =
        dataStore.data.first()[LAST_NOTIFIED_CHAT_AT] ?: 0L

    /**
     * Avança monotonicamente a marca d'água do último chat notificado.
     *
     * A guarda `timestampMillis > current` impede regressão por eventos fora de ordem entre
     * o listener em tempo real e o worker periódico.
     */
    suspend fun setLastNotifiedChatAt(timestampMillis: Long) {
        dataStore.edit { prefs ->
            val current = prefs[LAST_NOTIFIED_CHAT_AT] ?: 0L
            if (timestampMillis > current) {
                prefs[LAST_NOTIFIED_CHAT_AT] = timestampMillis
            }
        }
    }

    suspend fun getLastNotifiedFriendReqAt(): Long =
        dataStore.data.first()[LAST_NOTIFIED_FRIEND_REQ_AT] ?: 0L

    /** Avança monotonicamente a marca d'água de solicitações de amizade notificadas. */
    suspend fun setLastNotifiedFriendReqAt(timestampMillis: Long) {
        dataStore.edit { prefs ->
            val current = prefs[LAST_NOTIFIED_FRIEND_REQ_AT] ?: 0L
            if (timestampMillis > current) {
                prefs[LAST_NOTIFIED_FRIEND_REQ_AT] = timestampMillis
            }
        }
    }

    suspend fun getSeenPostReactionsJson(): String =
        dataStore.data.first()[SEEN_POST_REACTIONS_JSON].orEmpty()

    suspend fun setSeenPostReactionsJson(json: String) {
        dataStore.edit { prefs ->
            prefs[SEEN_POST_REACTIONS_JSON] = json
        }
    }

    suspend fun setLastSocialSyncMillis(timestampMillis: Long) {
        dataStore.edit { prefs ->
            prefs[LAST_SOCIAL_SYNC_MILLIS] = timestampMillis
        }
    }

    suspend fun setLastWorkoutSyncMillis(timestampMillis: Long) {
        dataStore.edit { prefs ->
            prefs[LAST_WORKOUT_SYNC_MILLIS] = timestampMillis
        }
    }

    /**
     * Remove apenas chaves vinculadas à conta/sessão no logout, preservando preferências locais
     * de dispositivo (tema, sensibilidade, tela ativa, haptics e horários de lembrete).
     */
    suspend fun clearSessionData() {
        dataStore.edit { prefs ->
            prefs.remove(ACTIVE_UID)
            prefs.remove(LAST_SOCIAL_SYNC_MILLIS)
            prefs.remove(LAST_WORKOUT_SYNC_MILLIS)
            prefs.remove(LAST_NOTIFIED_CHAT_AT)
            prefs.remove(LAST_NOTIFIED_FRIEND_REQ_AT)
            prefs.remove(SEEN_POST_REACTIONS_JSON)
        }
    }

    private companion object {
        const val DEFAULT_SENSOR_SENSITIVITY = "STANDARD"

        val ACTIVE_UID = stringPreferencesKey("active_uid")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SENSOR_SENSITIVITY = stringPreferencesKey("sensor_sensitivity")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val WORKOUT_FEEDBACK_HAPTICS = booleanPreferencesKey("workout_feedback_haptics")
        val NOTIFY_STREAK_REMINDER = booleanPreferencesKey("notify_streak_reminder")
        val STREAK_REMINDER_HOUR = intPreferencesKey("streak_reminder_hour")
        val STREAK_REMINDER_MINUTE = intPreferencesKey("streak_reminder_minute")
        val NOTIFY_RANKING_ALERTS = booleanPreferencesKey("notify_ranking_alerts")
        val NOTIFY_SOCIAL_ALERTS = booleanPreferencesKey("notify_social_alerts")
        val LAST_SOCIAL_SYNC_MILLIS = longPreferencesKey("last_social_sync_millis")
        val LAST_WORKOUT_SYNC_MILLIS = longPreferencesKey("last_workout_sync_millis")
        val LAST_NOTIFIED_CHAT_AT = longPreferencesKey("last_notified_chat_at")
        val LAST_NOTIFIED_FRIEND_REQ_AT = longPreferencesKey("last_notified_friend_req_at")
        val SEEN_POST_REACTIONS_JSON = stringPreferencesKey("seen_post_reactions_json")
    }
}
