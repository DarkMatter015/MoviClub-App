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
    version = 4,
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
