package com.moviclub.app.core.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Entidade Room para rotinas/fichas de academia criadas localmente pelo usuário (`gym_routines`).
 *
 * Os exercícios configurados são serializados em `exercises_json` e atualizados após cada
 * sessão concluída de musculação ([WorkoutRepositoryImpl.finalizeCompletedWorkout]).
 */
@Entity(
    tableName = "gym_routines",
    indices = [Index(value = ["uid", "updated_at"])]
)
data class GymRoutineEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "uid")
    val uid: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "notes")
    val notes: String,
    @ColumnInfo(name = "exercises_json")
    val exercisesJson: String,
    @ColumnInfo(name = "last_performed_at")
    val lastPerformedAt: Long?,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)
