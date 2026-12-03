package com.moviclub.app.core.data.mapper

import com.moviclub.app.core.data.local.entity.ModalityProgressEntity
import com.moviclub.app.core.data.local.entity.MonthlyHistoryEntity
import com.moviclub.app.core.data.local.entity.UserProfileEntity
import com.moviclub.app.core.data.remote.dto.UserMonthlyHistoryDto
import com.moviclub.app.core.data.remote.dto.UserProfileDto
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.ModalityProgress
import com.moviclub.app.core.domain.model.UserProfile
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.util.DateTimeKeys

fun UserProfileEntity.toDomain(
    modalityEntities: List<ModalityProgressEntity>
): UserProfile {
    val entityByModality = modalityEntities.associateBy { it.modality }
    val progressMap = Modality.entries.associateWith { modality ->
        val saved = entityByModality[modality.name]
        if (saved != null) {
            ModalityProgress(
                modality = modality,
                xp = saved.xp,
                level = saved.level.coerceAtLeast(1),
                workoutsCount = saved.workoutsCount,
                totalMinutes = saved.totalMinutes,
                totalDistanceMeters = saved.totalDistanceMeters
            )
        } else {
            ModalityProgress(modality = modality)
        }
    }

    val activeMonthKey = DateTimeKeys.currentMonthKey()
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
        val computedLevel = ((xp / GameRules.XP_PER_LEVEL).toInt() + 1).coerceAtLeast(1)
        ModalityProgressEntity(
            uid = resolvedUid,
            modality = modality.name,
            xp = xp,
            level = dto?.level?.coerceAtLeast(1) ?: computedLevel,
            workoutsCount = (dto?.workoutsCount ?: 0).coerceAtLeast(0),
            totalMinutes = (dto?.totalMinutes ?: 0L).coerceAtLeast(0L),
            totalDistanceMeters = (dto?.totalDistanceMeters ?: 0.0).coerceAtLeast(0.0)
        )
    }
}

fun defaultModalityEntities(uid: String): List<ModalityProgressEntity> =
    Modality.entries.map { modality ->
        ModalityProgressEntity(
            uid = uid,
            modality = modality.name,
            xp = 0L,
            level = 1,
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
