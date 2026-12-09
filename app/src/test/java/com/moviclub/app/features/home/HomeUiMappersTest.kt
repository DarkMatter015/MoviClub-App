package com.moviclub.app.features.home

import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.domain.model.Workout
import com.moviclub.app.core.sync.sanitizeSyncErrorForUser
import com.moviclub.app.features.home.components.buildHomeHeroCopy
import com.moviclub.app.features.home.components.buildWeekTimeline
import com.moviclub.app.features.home.components.formatFirstName
import com.moviclub.app.features.home.components.formatFriendsTodaySummary
import com.moviclub.app.features.home.components.formatHourMinute
import com.moviclub.app.features.home.components.formatLastSyncLabel
import com.moviclub.app.features.home.components.formatOfflineCacheLabel
import com.moviclub.app.features.home.components.resolveHomeSyncDisplayStatus
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeUiMappersTest {

    @Test
    fun formatFirstName_extractsFirstWordOrFallback() {
        assertEquals("Allan", formatFirstName("Allan Silva"))
        assertEquals("Atleta", formatFirstName("   "))
    }

    @Test
    fun formatFriendsTodaySummary_handlesEmptyOneTwoAndManyFriends() {
        assertEquals("Nenhum amigo treinou hoje ainda", formatFriendsTodaySummary(emptyList()))
        assertEquals(
            "Ana treinou hoje",
            formatFriendsTodaySummary(listOf(ActiveFriendSummary("1", "Ana Paula")))
        )
        assertEquals(
            "Ana e Lucas treinaram hoje",
            formatFriendsTodaySummary(
                listOf(
                    ActiveFriendSummary("1", "Ana Paula"),
                    ActiveFriendSummary("2", "Lucas Lima")
                )
            )
        )
        assertEquals(
            "Ana, Lucas e +2 treinaram hoje",
            formatFriendsTodaySummary(
                listOf(
                    ActiveFriendSummary("1", "Ana Paula"),
                    ActiveFriendSummary("2", "Lucas Lima"),
                    ActiveFriendSummary("3", "Bruno Costa"),
                    ActiveFriendSummary("4", "Carla Souza")
                )
            )
        )
    }

    @Test
    fun offlineFormatters_handleTimestampAndNull() {
        assertNull(formatHourMinute(0L))
        assertEquals("Offline • Atualizado às 14:20", formatOfflineCacheLabel("14:20"))
        assertEquals("Offline • Dados em cache", formatOfflineCacheLabel(null))
    }

    @Test
    fun buildWeekTimeline_marksWorkoutsAndTodayCorrectly() {
        val zone = ZoneOffset.UTC
        val wednesday = LocalDate.of(2026, 12, 9) // Quarta-feira
        val mondayMillis = LocalDate.of(2026, 12, 7).atStartOfDay(zone).toInstant().toEpochMilli()

        val timeline = buildWeekTimeline(
            workouts = listOf(
                Workout("w1", Modality.WALKING, 1200, 1500.0, 1.5, startedAt = mondayMillis, points = 80)
            ),
            today = wednesday,
            zoneId = zone
        )

        assertEquals(7, timeline.size)
        assertTrue(timeline[0].hasWorkout) // Segunda
        assertFalse(timeline[0].isToday)
        assertTrue(timeline[2].isToday) // Quarta
        assertFalse(timeline[2].hasWorkout)
    }

    @Test
    fun weeklyProgressFraction_clampsBetweenZeroAndOne() {
        assertEquals(0.5f, HomeUiState(weeklyCurrentProgress = 2, weeklyGoalTarget = 4).weeklyProgressFraction)
        assertEquals(1f, HomeUiState(weeklyCurrentProgress = 6, weeklyGoalTarget = 4).weeklyProgressFraction)
        assertEquals(0f, HomeUiState(weeklyCurrentProgress = 2, weeklyGoalTarget = 0).weeklyProgressFraction)
    }

    @Test
    fun buildHomeHeroCopy_adaptsToUserProgressState() {
        val streakState = HomeUiState(
            effectiveStreak = 5,
            trainedToday = false,
            weeklyGoalType = WeeklyGoalType.WORKOUTS_COUNT,
            weeklyCurrentProgress = 1,
            weeklyGoalTarget = 4,
            ranking = RankingSnapshotUi(position = 3, pointsToNextPosition = 40)
        )
        val (streakTitle, streakSub) = buildHomeHeroCopy(streakState)
        assertTrue(streakTitle.contains("5D"))
        assertTrue(streakSub.contains("40 pts para #2"))

        val trainedGoalDone = HomeUiState(
            trainedToday = true,
            pointsToday = 120,
            activeMinutesToday = 45,
            weeklyCurrentProgress = 4,
            weeklyGoalTarget = 4
        )
        val (doneTitle, doneSub) = buildHomeHeroCopy(trainedGoalDone)
        assertEquals("META SEMANAL CONCLUÍDA", doneTitle)
        assertTrue(doneSub.contains("+120 pts hoje"))
        assertTrue(doneSub.contains("45 min ativos"))
    }

    @Test
    fun resolveHomeSyncDisplayStatus_coversAllFiveStatesWithCorrectPriority() {
        assertEquals(
            HomeSyncDisplayStatus.SYNCING,
            resolveHomeSyncDisplayStatus(isOnline = true, isSyncing = true, pendingCount = 2, failedCount = 1)
        )
        assertEquals(
            HomeSyncDisplayStatus.OFFLINE,
            resolveHomeSyncDisplayStatus(isOnline = false, isSyncing = false, pendingCount = 2, failedCount = 1)
        )
        assertEquals(
            HomeSyncDisplayStatus.ERROR,
            resolveHomeSyncDisplayStatus(isOnline = true, isSyncing = false, pendingCount = 2, failedCount = 1)
        )
        assertEquals(
            HomeSyncDisplayStatus.PENDING,
            resolveHomeSyncDisplayStatus(isOnline = true, isSyncing = false, pendingCount = 2, failedCount = 0)
        )
        assertEquals(
            HomeSyncDisplayStatus.SYNCED,
            resolveHomeSyncDisplayStatus(isOnline = true, isSyncing = false, pendingCount = 0, failedCount = 0)
        )
    }

    @Test
    fun formatLastSyncLabel_handlesZeroTodayAndPastDates() {
        val zone = ZoneOffset.UTC
        assertNull(formatLastSyncLabel(0L, zone))
        assertNull(formatLastSyncLabel(-1L, zone))

        val todayAtNineThirty = LocalDate.now(zone).atTime(9, 30).toInstant(zone).toEpochMilli()
        assertEquals("hoje às 09:30", formatLastSyncLabel(todayAtNineThirty, zone))

        val pastDate = LocalDateTime.of(2025, 11, 5, 18, 45).toInstant(zone).toEpochMilli()
        assertEquals("05/11 às 18:45", formatLastSyncLabel(pastDate, zone))
    }

    @Test
    fun sanitizeSyncErrorForUser_removesFirebaseAndFirestoreAndMapsKnownErrors() {
        assertNull(sanitizeSyncErrorForUser(null))
        assertNull(sanitizeSyncErrorForUser("   "))

        assertEquals(
            "Sem conexão com a internet durante o envio.",
            sanitizeSyncErrorForUser("FirebaseNetworkException: Unable to resolve host")
        )
        assertEquals(
            "A conexão demorou mais que o esperado. Tente novamente.",
            sanitizeSyncErrorForUser("DEADLINE_EXCEEDED ao enviar")
        )
        assertEquals(
            "Serviço temporariamente indisponível. Tente novamente em instantes.",
            sanitizeSyncErrorForUser("Firestore UNAVAILABLE")
        )
        assertEquals(
            "Não foi possível confirmar sua sessão. Tente entrar novamente na sua conta.",
            sanitizeSyncErrorForUser("Permissão negada ao gravar no Firestore.")
        )
        assertEquals(
            "Não foi possível sincronizar no momento. Tente novamente em instantes.",
            sanitizeSyncErrorForUser("Erro interno do Firebase Firestore (INVALID_ARGUMENT)")
        )
        assertEquals(
            "Dados do treino rejeitados"
                .let { sanitizeSyncErrorForUser(it) },
            "Não foi possível sincronizar no momento. Tente novamente em instantes."
        )
        assertEquals(
            "Erro inesperado ao enviar",
            sanitizeSyncErrorForUser("  Erro inesperado ao enviar  ")
        )
    }
}