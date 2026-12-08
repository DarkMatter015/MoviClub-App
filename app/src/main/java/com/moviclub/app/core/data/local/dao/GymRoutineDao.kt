package com.moviclub.app.core.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.moviclub.app.core.data.local.entity.GymRoutineEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GymRoutineDao {

    @Query("SELECT * FROM gym_routines WHERE uid = :uid ORDER BY updated_at DESC")
    fun observeRoutines(uid: String): Flow<List<GymRoutineEntity>>

    @Query("SELECT * FROM gym_routines WHERE id = :id LIMIT 1")
    suspend fun getRoutineById(id: String): GymRoutineEntity?

    @Upsert
    suspend fun upsertRoutine(entity: GymRoutineEntity)

    @Query("DELETE FROM gym_routines WHERE id = :id")
    suspend fun deleteRoutine(id: String)

    @Query("UPDATE gym_routines SET last_performed_at = :timestampMillis WHERE id = :id")
    suspend fun markPerformed(id: String, timestampMillis: Long)
}
