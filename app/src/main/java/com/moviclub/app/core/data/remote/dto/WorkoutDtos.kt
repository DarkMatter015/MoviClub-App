package com.moviclub.app.core.data.remote.dto

import com.google.firebase.Timestamp

/**
 * DTO de treino individual persistido na coleção raiz `workouts/{workoutId}` do Firestore.
 *
 * Regras de segurança e desserialização:
 * - Por `firestore.rules`, documentos em `workouts` são **imutáveis após criação**
 *   (`allow update: if false; allow delete: if false;`), tornando o `id` determinístico (UUID)
 *   fundamental para idempotência na transação do [SyncWorkoutWorker].
 * - Todos os campos possuem valores padrão para fornecer construtor sem argumentos ao `toObject(...)`.
 */
data class WorkoutDto(
    val id: String = "",
    val uid: String = "",
    val userDisplayName: String = "",
    val modality: String = "WALKING",
    val description: String = "",
    val startedAt: Timestamp = Timestamp.now(),
    val endedAt: Timestamp = Timestamp.now(),
    val durationSec: Long = 0L,
    val activeDurationSec: Long = 0L,
    val distanceMeters: Double = 0.0,
    val steps: Int = 0,
    val avgIntensity: Double = 0.0,
    val maxIntensity: Double = 0.0,
    val intensitySamples: List<Double> = emptyList(),
    val routePolyline: String? = null,
    val modalityWeight: Double = 1.0,
    val points: Int = 0,
    val weeklyBonusAwarded: Int = 0,
    val monthKey: String = "",
    val weekKey: String = "",
    val caloriesKcal: Int = 0,
    val totalVolumeKg: Double = 0.0,
    val gymExercisesJson: String = "",
    val createdAt: Timestamp = Timestamp.now()
)
