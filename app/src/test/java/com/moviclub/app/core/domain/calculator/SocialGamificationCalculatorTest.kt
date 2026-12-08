package com.moviclub.app.core.domain.calculator

import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.PostAchievementBadge
import com.moviclub.app.core.domain.model.RankingEntry
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SocialGamificationCalculatorTest {

    @Test
    fun `computePostBadges includes earned workout milestones`() {
        val badges = SocialGamificationCalculator.computePostBadges(
            modality = Modality.RUNNING,
            activeDurationSec = 48 * 60L,
            distanceMeters = 5_400.0,
            points = 310,
            weeklyBonusAwarded = 100,
            effectiveStreak = 6
        )

        assertTrue(PostAchievementBadge.WEEKLY_GOAL_BONUS in badges)
        assertTrue(PostAchievementBadge.STREAK_5_PLUS in badges)
        assertTrue(PostAchievementBadge.HIGH_SCORE_SESSION in badges)
        assertTrue(PostAchievementBadge.ENDURANCE_45M in badges)
        assertTrue(PostAchievementBadge.DISTANCE_5K in badges)
    }

    @Test
    fun `computePostBadges omits distance badge for gym workouts`() {
        val badges = SocialGamificationCalculator.computePostBadges(
            modality = Modality.GYM,
            activeDurationSec = 30 * 60L,
            distanceMeters = 6_000.0,
            points = 180,
            weeklyBonusAwarded = 0,
            effectiveStreak = 3
        )

        assertEquals(listOf(PostAchievementBadge.STREAK_ACTIVE), badges)
    }

    @Test
    fun `computeLeagueProgress computes silver tier progress and rival callout`() {
        val entries = listOf(
            RankingEntry("u1", 1, "Ana", "ana_run", null, 820, 4, League.SILVER),
            RankingEntry("u2", 2, "Valber", "valber", null, 750, 3, League.SILVER)
        )

        val summary = SocialGamificationCalculator.computeLeagueProgress(
            currentPoints = 750,
            currentLeague = League.SILVER,
            entries = entries,
            currentUid = "u2",
            today = LocalDate.of(2026, 12, 7),
            yearMonth = YearMonth.of(2026, 12)
        )

        assertEquals(League.SILVER, summary.currentLeague)
        assertEquals(League.GOLD, summary.nextLeague)
        assertEquals(750, summary.pointsToNextLeague)
        assertEquals(0.25f, summary.progressFraction, 0.001f)
        assertEquals(2, summary.userRank)
        assertEquals(25, summary.daysUntilMonthlyReset)
        assertTrue(summary.rivalCallout.contains("71 pts"))
        assertTrue(summary.rivalCallout.contains("@ana_run"))
    }

    @Test
    fun `computeLeagueProgress handles diamond tier with no next league`() {
        val summary = SocialGamificationCalculator.computeLeagueProgress(
            currentPoints = 3500,
            currentLeague = League.DIAMOND,
            entries = listOf(
                RankingEntry("u1", 1, "Valber", "valber", null, 3500, 14, League.DIAMOND)
            ),
            currentUid = "u1",
            today = LocalDate.of(2026, 12, 31),
            yearMonth = YearMonth.of(2026, 12)
        )

        assertEquals(League.DIAMOND, summary.currentLeague)
        assertNull(summary.nextLeague)
        assertEquals(0, summary.pointsToNextLeague)
        assertEquals(1f, summary.progressFraction, 0.001f)
        assertEquals(1, summary.daysUntilMonthlyReset)
        assertTrue(summary.rivalCallout.contains("lidera"))
    }

    @Test
    fun `buildDeterministicChatId is symmetric regardless of participant order`() {
        val id1 = SocialGamificationCalculator.buildDeterministicChatId("uid_b", "uid_a")
        val id2 = SocialGamificationCalculator.buildDeterministicChatId("uid_a", "uid_b")
        assertEquals("uid_a_uid_b", id1)
        assertEquals(id1, id2)
    }
}
