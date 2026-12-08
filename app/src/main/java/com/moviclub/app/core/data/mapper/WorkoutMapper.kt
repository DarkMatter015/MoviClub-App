package com.moviclub.app.core.data.mapper

import com.google.firebase.Timestamp
import com.moviclub.app.core.data.local.entity.WorkoutEntity
import com.moviclub.app.core.data.remote.dto.WorkoutDto
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.SyncStatus
import com.moviclub.app.core.domain.model.Workout
import com.moviclub.app.core.domain.model.WorkoutStatus
import com.moviclub.app.core.util.DateTimeKeys
import java.util.Date
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val workoutMapperJson = Json { ignoreUnknownKeys = true }

fun WorkoutEntity.toDomain(): Workout {
    val parsedSamples = runCatching {
        if (intensitySamplesJson.isBlank()) {
            emptyList()
        } else {
            workoutMapperJson.decodeFromString<List<Float>>(intensitySamplesJson)
        }
    }.getOrDefault(emptyList())

    return Workout(
        id = id,
        modality = Modality.fromNameOrDefault(modality),
        durationSeconds = durationSec,
        distanceMeters = distanceMeters,
        averageIntensity = avgIntensity.toDouble(),
        startedAt = startedAt,
        description = description.takeIf { it.isNotBlank() },
        points = points,
        syncStatus = SyncStatus.fromNameOrDefault(syncStatus),
        uid = uid,
        endedAt = endedAt,
        activeDurationSec = activeDurationSec,
        steps = steps,
        maxIntensity = maxIntensity,
        intensitySamples = parsedSamples,
        routePolyline = routePolyline,
        modalityWeight = modalityWeight,
        weeklyBonusAwarded = weeklyBonusAwarded,
        monthKey = monthKey,
        weekKey = weekKey,
        status = WorkoutStatus.fromNameOrDefault(status),
        syncAttempts = syncAttempts,
        lastSyncError = lastSyncError,
        syncedAt = syncedAt
    )
}

fun Workout.toEntity(): WorkoutEntity {
    val resolvedMonthKey = monthKey.ifBlank {
        if (startedAt > 0L) DateTimeKeys.monthKeyFromEpochMillis(startedAt)
        else DateTimeKeys.currentMonthKey()
    }
    val resolvedWeekKey = weekKey.ifBlank {
        if (startedAt > 0L) DateTimeKeys.weekKeyFromEpochMillis(startedAt)
        else DateTimeKeys.currentWeekKey()
    }

    return WorkoutEntity(
        id = id,
        uid = uid,
        modality = modality.name,
        description = description.orEmpty(),
        startedAt = startedAt,
        endedAt = endedAt,
        durationSec = durationSeconds,
        activeDurationSec = activeDurationSec,
        distanceMeters = distanceMeters,
        steps = steps,
        avgIntensity = averageIntensity.toFloat(),
        maxIntensity = maxIntensity,
        intensitySamplesJson = workoutMapperJson.encodeToString(intensitySamples),
        routePolyline = routePolyline,
        modalityWeight = modalityWeight,
        points = points,
        weeklyBonusAwarded = weeklyBonusAwarded,
        monthKey = resolvedMonthKey,
        weekKey = resolvedWeekKey,
        status = status.name,
        syncStatus = syncStatus.name,
        syncAttempts = syncAttempts,
        lastSyncError = lastSyncError,
        syncedAt = syncedAt
    )
}

fun WorkoutDto.toEntity(fallbackId: String, fallbackUid: String): WorkoutEntity {
    val resolvedId = id.ifBlank { fallbackId }
    val resolvedUid = uid.ifBlank { fallbackUid }
    val startedMillis = startedAt.toDate().time
    val endedMillis = endedAt.toDate().time
    val syncedMillis = createdAt.toDate().time
    val resolvedModality = Modality.fromNameOrDefault(modality)
    val resolvedMonthKey = monthKey.ifBlank { DateTimeKeys.monthKeyFromEpochMillis(startedMillis) }
    val resolvedWeekKey = weekKey.ifBlank { DateTimeKeys.weekKeyFromEpochMillis(startedMillis) }
    val floatSamples = intensitySamples.map { it.toFloat() }

    return WorkoutEntity(
        id = resolvedId,
        uid = resolvedUid,
        modality = resolvedModality.name,
        description = description,
        startedAt = startedMillis,
        endedAt = endedMillis,
        durationSec = durationSec.coerceAtLeast(0L),
        activeDurationSec = activeDurationSec.coerceAtLeast(0L),
        distanceMeters = distanceMeters.coerceAtLeast(0.0),
        steps = steps.coerceAtLeast(0),
        avgIntensity = avgIntensity.toFloat().coerceAtLeast(0f),
        maxIntensity = maxIntensity.toFloat().coerceAtLeast(0f),
        intensitySamplesJson = workoutMapperJson.encodeToString(floatSamples),
        routePolyline = routePolyline,
        modalityWeight = modalityWeight.takeIf { it > 0.0 } ?: resolvedModality.multiplier,
        points = points.coerceAtLeast(0),
        weeklyBonusAwarded = weeklyBonusAwarded.coerceAtLeast(0),
        monthKey = resolvedMonthKey,
        weekKey = resolvedWeekKey,
        status = WorkoutStatus.COMPLETED.name,
        syncStatus = SyncStatus.SYNCED.name,
        syncAttempts = 0,
        lastSyncError = null,
        syncedAt = syncedMillis
    )
}

fun Workout.toDto(userDisplayName: String): WorkoutDto = WorkoutDto(
    id = id,
    uid = uid,
    userDisplayName = userDisplayName,
    modality = modality.name,
    description = description.orEmpty(),
    startedAt = Timestamp(Date(startedAt)),
    endedAt = Timestamp(Date(endedAt ?: startedAt)),
    durationSec = durationSeconds,
    activeDurationSec = activeDurationSec,
    distanceMeters = distanceMeters,
    steps = steps,
    avgIntensity = averageIntensity,
    maxIntensity = maxIntensity.toDouble(),
    intensitySamples = intensitySamples.map { it.toDouble() },
    routePolyline = routePolyline,
    modalityWeight = modalityWeight,
    points = points,
    weeklyBonusAwarded = weeklyBonusAwarded,
    monthKey = monthKey,
    weekKey = weekKey,
    createdAt = Timestamp.now()
)
