package com.moviclub.app.features.profile

import com.moviclub.app.core.domain.model.League
import com.moviclub.app.features.profile.components.formatInitials
import com.moviclub.app.features.profile.components.formatLogoutWarningMessage
import com.moviclub.app.features.profile.components.formatPrivacySubtitle
import com.moviclub.app.features.profile.components.formatStreak
import com.moviclub.app.features.profile.components.formatSyncSubtitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileViewModelTest {

    @Test
    fun hasPendingWorkouts_returnsTrueOnlyWhenPendingCountIsGreaterThanZero() {
        assertFalse(ProfileUiState(pendingSyncCount = 0).hasPendingWorkouts)
        assertTrue(ProfileUiState(pendingSyncCount = 1).hasPendingWorkouts)
        assertTrue(ProfileUiState(pendingSyncCount = 3).hasPendingWorkouts)
    }

    @Test
    fun formatInitials_handlesNormalBlankAndSingleNames() {
        assertEquals("AS", formatInitials("Allan Silva"))
        assertEquals("A", formatInitials("Allan"))
        assertEquals("MC", formatInitials("   "))
    }

    @Test
    fun formatSyncSubtitle_handlesZeroSingularAndPlural() {
        assertEquals("Tudo sincronizado", formatSyncSubtitle(0))
        assertEquals("1 treino na fila", formatSyncSubtitle(1))
        assertEquals("2 treinos na fila", formatSyncSubtitle(2))
    }

    @Test
    fun formatStreak_formatsDaysAndAvoidsNegativeValues() {
        assertEquals("14d", formatStreak(14))
        assertEquals("0d", formatStreak(0))
        assertEquals("0d", formatStreak(-3))
    }

    @Test
    fun formatPrivacySubtitle_switchesMessageByVisibility() {
        assertEquals(
            "Seu perfil aparece na classificação global",
            formatPrivacySubtitle(isPublic = true)
        )
        assertEquals(
            "Seu perfil está oculto no Ranking Global",
            formatPrivacySubtitle(isPublic = false)
        )
    }

    @Test
    fun formatLogoutWarningMessage_usesCorrectSingularAndPlural() {
        assertTrue(formatLogoutWarningMessage(1).contains("1 treino salvo apenas neste dispositivo"))
        assertTrue(formatLogoutWarningMessage(2).contains("2 treinos salvos apenas neste dispositivo"))
    }

    @Test
    fun leagues_haveExpectedDisplayNamesAndOrder() {
        assertEquals("Bronze", League.BRONZE.displayName)
        assertEquals("Prata", League.SILVER.displayName)
        assertEquals("Ouro", League.GOLD.displayName)
        assertEquals("Diamante", League.DIAMOND.displayName)
    }
}