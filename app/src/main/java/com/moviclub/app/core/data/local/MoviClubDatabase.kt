package com.moviclub.app.core.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.moviclub.app.core.data.local.dao.UserDao
import com.moviclub.app.core.data.local.entity.ModalityProgressEntity
import com.moviclub.app.core.data.local.entity.MonthlyHistoryEntity
import com.moviclub.app.core.data.local.entity.UserProfileEntity

@Database(
    entities = [
        UserProfileEntity::class,
        ModalityProgressEntity::class,
        MonthlyHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MoviClubDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao

    companion object {
        const val DATABASE_NAME = "moviclub.db"
    }
}
