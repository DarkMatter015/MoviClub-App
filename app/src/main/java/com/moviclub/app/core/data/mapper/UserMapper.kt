package com.moviclub.app.core.data.mapper

import com.google.firebase.Timestamp
import com.moviclub.app.core.data.local.entity.ModalityProgressEntity
import com.moviclub.app.core.data.local.entity.MonthlyHistoryEntity
import com.moviclub.app.core.data.local.entity.UserProfileEntity
import com.moviclub.app.core.data.remote.dto.ModalityStatsDto
import com.moviclub.app.core.data.remote.dto.UserMonthlyHistoryDto
import com.moviclub.app.core.data.remote.dto.UserProfileDto
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.calculator.LevelCalculator
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.ModalityProgress
import com.moviclub.app.core.domain.model.UserProfile
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.util.DateTimeKeys
import java.util.Date

/**
 * Converte [UserProfileEntity] + lista de [ModalityProgressEntity] no modelo de domínio [UserProfile].
 *
 * Pontos importantes:
 * - Preenche modalidades ausentes com progresso zerado para manter o mapa completo na UI.
 * - Recalcula o nível via [LevelCalculator.levelFor] para evitar divergência caso a regra evolua.
 * - Na virada de mês (`currentMonthKey != activeMonthKey`), zera os pontos/liga exibidos do mês
 *   atual sem apagar o histórico consolidado em `monthly_history`.
 */
fun UserProfileEntity.toDomain(
    modalityEntities: List<ModalityProgressEntity>
): UserProfile {
    val entityByModality = modalityEntities.associateBy { it.modality }
    val progressMap = Modality.entries.associateWith { modality ->
        val saved = entityByModality[modality.name]
        if (saved != null) {
            val xp = saved.xp.coerceAtLeast(0L)
            val workoutsCount = saved.workoutsCount.coerceAtLeast(0)
            val level = LevelCalculator.levelFor(xp = xp, workoutsCount = workoutsCount)
            ModalityProgress(
                modality = modality,
                xp = xp,
                level = level,
                xpIntoLevel = if (level == 0) 0L else xp % GameRules.XP_PER_LEVEL,
                xpForNextLevel = GameRules.XP_PER_LEVEL,
                workoutsCount = workoutsCount,
                totalMinutes = saved.totalMinutes.coerceAtLeast(0L),
                totalDistanceMeters = saved.totalDistanceMeters.coerceAtLeast(0.0)
            )
        } else {
            ModalityProgress(modality = modality)
        }
    }

    val activeMonthKey = DateTimeKeys.currentMonthKey()
    // Se o registro local ainda aponta para um mês anterior, o ciclo mensal vigente começa zerado.
    val effectiveMonthPoints = if (currentMonthKey == activeMonthKey) currentMonthPoints else 0

    return UserProfile(
        uid = uid,
        displayName = displayName,
        username = username,
        photoUrl = photoUrl,
        profileScore = profileScore.coerceIn(0, 100),
        currentStreak = currentStreak,
        bestStreak = bestStreak,
        lastWorkoutDate = lastWorkoutDate,
        weeklyGoalType = WeeklyGoalType.fromNameOrDefault(weeklyGoalType),
        weeklyGoalTarget = weeklyGoalTarget,
        lastWeeklyBonusWeekKey = lastWeeklyBonusWeekKey,
        currentMonthKey = activeMonthKey,
        currentMonthPoints = effectiveMonthPoints,
        currentLeague = League.fromPoints(effectiveMonthPoints),
        totalWorkouts = totalWorkouts,
        totalPoints = totalPoints,
        totalActiveMinutes = totalActiveMinutes,
        modalityProgress = progressMap,
        isPublicOnGlobalRanking = isPublicRanking,
        createdAt = createdAt
    )
}

/** Converte [UserProfileDto] do Firestore em [UserProfileEntity], sanitizando contadores e fallbacks. */
fun UserProfileDto.toEntity(fallbackUid: String): UserProfileEntity {
    val resolvedUid = uid.ifBlank { fallbackUid }
    val resolvedMonthKey = currentMonthKey.ifBlank { DateTimeKeys.currentMonthKey() }
    val createdMillis = createdAt.toDate().time
    val updatedMillis = updatedAt.toDate().time

    return UserProfileEntity(
        uid = resolvedUid,
        displayName = displayName.ifBlank { "Atleta MoviClub" },
        username = username.trim().lowercase(),
        photoUrl = photoUrl,
        profileScore = profileScore.coerceIn(0, 100),
        currentStreak = currentStreak.coerceAtLeast(0),
        bestStreak = bestStreak.coerceAtLeast(0),
        lastWorkoutDate = lastWorkoutDate,
        weeklyGoalType = WeeklyGoalType.fromNameOrDefault(weeklyGoalType).name,
        weeklyGoalTarget = weeklyGoalTarget.takeIf { it > 0 }
            ?: GameRules.DEFAULT_WEEKLY_WORKOUTS_TARGET,
        lastWeeklyBonusWeekKey = lastWeeklyBonusWeekKey,
        currentMonthKey = resolvedMonthKey,
        currentMonthPoints = currentMonthPoints.coerceAtLeast(0),
        currentLeague = League.fromNameOrDefault(currentLeague).name,
        totalWorkouts = totalWorkouts.coerceAtLeast(0),
        totalPoints = totalPoints.coerceAtLeast(0L),
        totalActiveMinutes = totalActiveMinutes.coerceAtLeast(0L),
        isPublicRanking = isPublicOnGlobalRanking,
        createdAt = createdMillis,
        updatedAt = updatedMillis
    )
}

fun UserProfileDto.toModalityEntities(fallbackUid: String): List<ModalityProgressEntity> {
    val resolvedUid = uid.ifBlank { fallbackUid }
    return Modality.entries.map { modality ->
        val dto = modalityStats[modality.name]
        val xp = (dto?.xp ?: 0L).coerceAtLeast(0L)
        val workoutsCount = (dto?.workoutsCount ?: 0).coerceAtLeast(0)
        val computedLevel = LevelCalculator.levelFor(xp = xp, workoutsCount = workoutsCount)
        ModalityProgressEntity(
            uid = resolvedUid,
            modality = modality.name,
            xp = xp,
            level = computedLevel,
            workoutsCount = workoutsCount,
            totalMinutes = (dto?.totalMinutes ?: 0L).coerceAtLeast(0L),
            totalDistanceMeters = (dto?.totalDistanceMeters ?: 0.0).coerceAtLeast(0.0)
        )
    }
}

fun UserProfileEntity.toDto(
    modalityEntities: List<ModalityProgressEntity>
): UserProfileDto {
    val entityByModality = modalityEntities.associateBy { it.modality }
    val modalityStats = Modality.entries.associate { modality ->
        val saved = entityByModality[modality.name]
        modality.name to ModalityStatsDto(
            xp = saved?.xp ?: 0L,
            level = saved?.level ?: 0,
            workoutsCount = saved?.workoutsCount ?: 0,
            totalMinutes = saved?.totalMinutes ?: 0L,
            totalDistanceMeters = saved?.totalDistanceMeters ?: 0.0
        )
    }

    return UserProfileDto(
        uid = uid,
        displayName = displayName,
        username = username,
        photoUrl = photoUrl,
        profileScore = profileScore,
        currentStreak = currentStreak,
        bestStreak = bestStreak,
        lastWorkoutDate = lastWorkoutDate,
        weeklyGoalType = weeklyGoalType,
        weeklyGoalTarget = weeklyGoalTarget,
        lastWeeklyBonusWeekKey = lastWeeklyBonusWeekKey,
        currentMonthKey = currentMonthKey,
        currentMonthPoints = currentMonthPoints,
        currentLeague = currentLeague,
        totalWorkouts = totalWorkouts,
        totalPoints = totalPoints,
        totalActiveMinutes = totalActiveMinutes,
        modalityStats = modalityStats,
        isPublicOnGlobalRanking = isPublicRanking,
        createdAt = Timestamp(Date(createdAt)),
        updatedAt = Timestamp(Date(updatedAt))
    )
}

fun defaultModalityEntities(uid: String): List<ModalityProgressEntity> =
    Modality.entries.map { modality ->
        ModalityProgressEntity(
            uid = uid,
            modality = modality.name,
            xp = 0L,
            level = 0,
            workoutsCount = 0,
            totalMinutes = 0L,
            totalDistanceMeters = 0.0
        )
    }

fun UserMonthlyHistoryDto.toEntity(uid: String, fallbackMonthKey: String): MonthlyHistoryEntity =
    MonthlyHistoryEntity(
        uid = uid,
        monthKey = monthKey.ifBlank { fallbackMonthKey },
        points = points.coerceAtLeast(0),
        workoutsCount = workoutsCount.coerceAtLeast(0),
        finalLeague = League.fromNameOrDefault(finalLeague).name,
        activeMinutes = activeMinutes.coerceAtLeast(0L),
        finalGlobalRank = null
    )
