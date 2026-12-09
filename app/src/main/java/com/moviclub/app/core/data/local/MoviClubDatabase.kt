package com.moviclub.app.core.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.moviclub.app.core.data.local.dao.GymRoutineDao
import com.moviclub.app.core.data.local.dao.SocialCacheDao
import com.moviclub.app.core.data.local.dao.UserDao
import com.moviclub.app.core.data.local.dao.WorkoutDao
import com.moviclub.app.core.data.local.entity.CachedChatMessageEntity
import com.moviclub.app.core.data.local.entity.CachedFeedPostEntity
import com.moviclub.app.core.data.local.entity.CachedFriendEntity
import com.moviclub.app.core.data.local.entity.CachedGroupEntity
import com.moviclub.app.core.data.local.entity.CachedRankingEntryEntity
import com.moviclub.app.core.data.local.entity.GymRoutineEntity
import com.moviclub.app.core.data.local.entity.ModalityProgressEntity
import com.moviclub.app.core.data.local.entity.MonthlyHistoryEntity
import com.moviclub.app.core.data.local.entity.RecordingIntensitySampleEntity
import com.moviclub.app.core.data.local.entity.RecordingRoutePointEntity
import com.moviclub.app.core.data.local.entity.UserProfileEntity
import com.moviclub.app.core.data.local.entity.WorkoutEntity

/**
 * Banco de dados Room central do aplicativo (`moviclub.db`, versão 5).
 *
 * Atua como Single Source of Truth (SSOT) local em duas camadas conceituais:
 * 1. **Domínio offline-first autoritativo**: `user_profile`, `modality_progress`, `monthly_history`,
 *    `workouts`, `recording_route_points`, `recording_intensity_samples` e `gym_routines`.
 *    Escritas acontecem primeiro aqui e são enviadas ao Firestore pelo [SyncWorkoutWorker].
 * 2. **Cache de leitura social**: tabelas `cached_*` (`friends`, `groups`, `rankings`, `feed_posts`,
 *    `chat_messages`), populadas sob demanda a partir do Firestore para navegação offline/instantânea.
 */
@Database(
    entities = [
        UserProfileEntity::class,
        ModalityProgressEntity::class,
        MonthlyHistoryEntity::class,
        WorkoutEntity::class,
        RecordingRoutePointEntity::class,
        RecordingIntensitySampleEntity::class,
        CachedFriendEntity::class,
        CachedGroupEntity::class,
        CachedRankingEntryEntity::class,
        CachedFeedPostEntity::class,
        CachedChatMessageEntity::class,
        GymRoutineEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class MoviClubDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun socialCacheDao(): SocialCacheDao
    abstract fun gymRoutineDao(): GymRoutineDao

    companion object {
        const val DATABASE_NAME = "moviclub.db"
    }
}
