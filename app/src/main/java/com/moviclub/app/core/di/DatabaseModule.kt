package com.moviclub.app.core.di

import android.content.Context
import androidx.room.Room
import com.moviclub.app.core.data.local.MoviClubDatabase
import com.moviclub.app.core.data.local.dao.GymRoutineDao
import com.moviclub.app.core.data.local.dao.SocialCacheDao
import com.moviclub.app.core.data.local.dao.UserDao
import com.moviclub.app.core.data.local.dao.WorkoutDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideMoviClubDatabase(
        @ApplicationContext context: Context
    ): MoviClubDatabase = Room.databaseBuilder(
        context,
        MoviClubDatabase::class.java,
        MoviClubDatabase.DATABASE_NAME
    )
        .fallbackToDestructiveMigration(true)
        .build()

    @Provides
    @Singleton
    fun provideUserDao(database: MoviClubDatabase): UserDao = database.userDao()

    @Provides
    @Singleton
    fun provideWorkoutDao(database: MoviClubDatabase): WorkoutDao = database.workoutDao()

    @Provides
    @Singleton
    fun provideSocialCacheDao(database: MoviClubDatabase): SocialCacheDao = database.socialCacheDao()

    @Provides
    @Singleton
    fun provideGymRoutineDao(database: MoviClubDatabase): GymRoutineDao = database.gymRoutineDao()
}
