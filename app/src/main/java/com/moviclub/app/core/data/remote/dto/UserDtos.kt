package com.moviclub.app.core.data.remote.dto

import com.google.firebase.Timestamp

/**
 * DTO de reserva/unicidade de `@username` na coleção raiz `usernames/{username}`.
 *
 * Mantém valores padrão em todos os campos para gerar o construtor sem argumentos exigido
 * pela desserialização reflexiva do Firestore (`DocumentSnapshot.toObject(...)`).
 */
data class UsernameLookupDto(
    val uid: String = "",
    val createdAt: Timestamp = Timestamp.now()
)

/**
 * DTO principal do atleta armazenado em `users/{uid}` no Cloud Firestore.
 *
 * Invariantes críticos de serialização Firestore:
 * - Todos os parâmetros possuem valor padrão para garantir construtor sem argumentos para `toObject(...)`.
 * - `@field:JvmField` em [isPublicOnGlobalRanking] é obrigatório: sem ele, o Kotlin gera getter
 *   `isPublicOnGlobalRanking()` que o Firestore serializaria como `"publicOnGlobalRanking"` em vez
 *   do nome exato do campo, quebrando regras e queries.
 */
data class UserProfileDto(
    val uid: String = "",
    val displayName: String = "",
    val username: String = "",
    val photoUrl: String? = null,
    val profileScore: Int = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val lastWorkoutDate: String? = null,
    val weeklyGoalType: String = "WORKOUTS_COUNT",
    val weeklyGoalTarget: Int = 3,
    val lastWeeklyBonusWeekKey: String? = null,
    val currentMonthKey: String = "",
    val currentMonthPoints: Int = 0,
    val currentLeague: String = "BRONZE",
    val totalWorkouts: Int = 0,
    val totalPoints: Long = 0L,
    val totalActiveMinutes: Long = 0L,
    val modalityStats: Map<String, ModalityStatsDto> = emptyMap(),
    // @field:JvmField preserva o nome "isPublicOnGlobalRanking" no Firestore (evita prefixo "is" removido no JavaBean).
    @field:JvmField
    val isPublicOnGlobalRanking: Boolean = true,
    val createdAt: Timestamp = Timestamp.now(),
    val updatedAt: Timestamp = Timestamp.now()
)

/** Estatísticas aninhadas no mapa `modalityStats` de `users/{uid}` por nome da modalidade. */
data class ModalityStatsDto(
    val xp: Long = 0L,
    val level: Int = 0,
    val workoutsCount: Int = 0,
    val totalMinutes: Long = 0L,
    val totalDistanceMeters: Double = 0.0
)

/**
 * DTO da subcoleção `users/{uid}/monthly_history/{monthKey}`.
 * Atualizado atomicamente no Estágio 1 do [SyncWorkoutWorker] a cada treino sincronizado.
 */
data class UserMonthlyHistoryDto(
    val monthKey: String = "",
    val points: Int = 0,
    val workoutsCount: Int = 0,
    val finalLeague: String = "BRONZE",
    val activeMinutes: Long = 0L,
    val updatedAt: Timestamp = Timestamp.now()
)
