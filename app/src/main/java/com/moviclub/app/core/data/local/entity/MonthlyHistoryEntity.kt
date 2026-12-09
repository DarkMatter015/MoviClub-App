package com.moviclub.app.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity

/**
 * Entidade Room que armazena o histórico consolidado por mês (`yyyy-MM`) na tabela `monthly_history`.
 *
 * Espelha a subcoleção `users/{uid}/monthly_history/{monthKey}` no Firestore, preservando pontos,
 * quantidade de treinos, liga alcançada e posição global final de ciclos encerrados.
 */
@Entity(
    tableName = "monthly_history",
    primaryKeys = ["uid", "month_key"]
)
data class MonthlyHistoryEntity(
    @ColumnInfo(name = "uid")
    val uid: String,
    @ColumnInfo(name = "month_key")
    val monthKey: String,
    @ColumnInfo(name = "points")
    val points: Int,
    @ColumnInfo(name = "workouts_count")
    val workoutsCount: Int,
    @ColumnInfo(name = "final_league")
    val finalLeague: String,
    @ColumnInfo(name = "active_minutes")
    val activeMinutes: Long,
    @ColumnInfo(name = "final_global_rank")
    val finalGlobalRank: Int? = null
)
