package com.moviclub.app.core.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.moviclub.app.core.data.local.entity.GymRoutineEntity
import kotlinx.coroutines.flow.Flow

/**
 * DAO responsável pelas rotinas de musculação armazenadas localmente no Room.
 *
 * As rotinas de academia são persistidas localmente por usuário (`uid`) e atualizadas
 * automaticamente ao finalizar treinos de musculação para lembrar cargas/séries anteriores.
 */
@Dao
interface GymRoutineDao {

    /** Observa as rotinas do usuário ordenadas pela modificação mais recente. */
    @Query("SELECT * FROM gym_routines WHERE uid = :uid ORDER BY updated_at DESC")
    fun observeRoutines(uid: String): Flow<List<GymRoutineEntity>>

    @Query("SELECT * FROM gym_routines WHERE id = :id LIMIT 1")
    suspend fun getRoutineById(id: String): GymRoutineEntity?

    @Upsert
    suspend fun upsertRoutine(entity: GymRoutineEntity)

    @Query("DELETE FROM gym_routines WHERE id = :id")
    suspend fun deleteRoutine(id: String)

    /** Registra o timestamp da última execução mesmo se a rotina não tiver merge detalhado. */
    @Query("UPDATE gym_routines SET last_performed_at = :timestampMillis WHERE id = :id")
    suspend fun markPerformed(id: String, timestampMillis: Long)
}
