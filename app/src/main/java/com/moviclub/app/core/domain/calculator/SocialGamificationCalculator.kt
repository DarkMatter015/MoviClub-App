package com.moviclub.app.core.domain.calculator

import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.LeagueProgressSummary
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.PostAchievementBadge
import com.moviclub.app.core.domain.model.RankingEntry
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Regras puras de gamificação social: badges automáticos em posts de treino,
 * resumo de progresso na liga mensal e geração determinística de IDs de chat 1-para-1.
 */
object SocialGamificationCalculator {

    private const val HIGH_SCORE_THRESHOLD = 250
    private const val ENDURANCE_SECONDS_THRESHOLD = 45 * 60L
    private const val DISTANCE_METERS_THRESHOLD = 5_000.0
    private const val STREAK_MILESTONE_DAYS = 5

    /** Deriva as conquistas exibidas no card do feed com base nas métricas da sessão publicada. */
    fun computePostBadges(
        modality: Modality,
        activeDurationSec: Long,
        distanceMeters: Double,
        points: Int,
        weeklyBonusAwarded: Int,
        effectiveStreak: Int
    ): List<PostAchievementBadge> = buildList {
        if (weeklyBonusAwarded > 0) {
            add(PostAchievementBadge.WEEKLY_GOAL_BONUS)
        }
        if (effectiveStreak >= STREAK_MILESTONE_DAYS) {
            add(PostAchievementBadge.STREAK_5_PLUS)
        } else if (effectiveStreak >= 2) {
            add(PostAchievementBadge.STREAK_ACTIVE)
        }
        if (points >= HIGH_SCORE_THRESHOLD) {
            add(PostAchievementBadge.HIGH_SCORE_SESSION)
        }
        if (activeDurationSec >= ENDURANCE_SECONDS_THRESHOLD) {
            add(PostAchievementBadge.ENDURANCE_45M)
        }
        if (modality.usesLocation && distanceMeters >= DISTANCE_METERS_THRESHOLD) {
            add(PostAchievementBadge.DISTANCE_5K)
        }
    }

    /**
     * Resume o avanço do usuário dentro da liga do mês atual, calcula pontos restantes para a
     * próxima faixa, identifica o rival imediato acima no ranking e contabiliza dias até o reset mensal.
     */
    fun computeLeagueProgress(
        currentPoints: Int,
        currentLeague: League,
        entries: List<RankingEntry>,
        currentUid: String,
        today: LocalDate = LocalDate.now(),
        yearMonth: YearMonth = YearMonth.now()
    ): LeagueProgressSummary {
        val safePoints = currentPoints.coerceAtLeast(0)
        // Mantém monotonicidade da liga dentro do mesmo mês mesmo se o perfil estiver ligeiramente à frente.
        val resolvedLeague = League.fromPoints(safePoints).let { computed ->
            if (computed.ordinal >= currentLeague.ordinal) computed else currentLeague
        }

        val nextLeague = when (resolvedLeague) {
            League.BRONZE -> League.SILVER
            League.SILVER -> League.GOLD
            League.GOLD -> League.DIAMOND
            League.DIAMOND -> null
        }

        val (pointsToNext, progressFraction) = when (resolvedLeague) {
            League.BRONZE -> {
                val target = GameRules.SILVER_MIN_POINTS
                val remaining = (target - safePoints).coerceAtLeast(0)
                val fraction = (safePoints.toFloat() / target.toFloat()).coerceIn(0f, 1f)
                remaining to fraction
            }
            League.SILVER -> {
                val floor = GameRules.SILVER_MIN_POINTS
                val span = (GameRules.GOLD_MIN_POINTS - floor).coerceAtLeast(1)
                val remaining = (GameRules.GOLD_MIN_POINTS - safePoints).coerceAtLeast(0)
                val fraction = ((safePoints - floor).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                remaining to fraction
            }
            League.GOLD -> {
                val floor = GameRules.GOLD_MIN_POINTS
                val span = (GameRules.DIAMOND_MIN_POINTS - floor).coerceAtLeast(1)
                val remaining = (GameRules.DIAMOND_MIN_POINTS - safePoints).coerceAtLeast(0)
                val fraction = ((safePoints - floor).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                remaining to fraction
            }
            League.DIAMOND -> 0 to 1f
        }

        val userEntry = entries.firstOrNull { it.uid == currentUid }
        val userRank = userEntry?.position
        val rivalCallout = buildRivalCallout(
            safePoints = safePoints,
            userEntry = userEntry,
            entries = entries
        )

        // Inclui o dia de hoje na contagem (+1) para refletir dias restantes inteiros até a virada do mês.
        val daysLeft = ChronoUnit.DAYS.between(today, yearMonth.atEndOfMonth())
            .toInt()
            .coerceAtLeast(0) + 1

        val ptBr = Locale.forLanguageTag("pt-BR")
        val rawMonth = yearMonth.month.getDisplayName(TextStyle.FULL, ptBr)
            .replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase(ptBr) else ch.toString() }
        val monthTitle = "$rawMonth ${yearMonth.year}"

        return LeagueProgressSummary(
            currentLeague = resolvedLeague,
            currentPoints = safePoints,
            nextLeague = nextLeague,
            pointsToNextLeague = pointsToNext,
            progressFraction = progressFraction,
            userRank = userRank,
            rivalCallout = rivalCallout,
            daysUntilMonthlyReset = daysLeft,
            monthDisplayTitle = monthTitle
        )
    }

    /** Gera um identificador único e simétrico de conversa entre dois UIDs ordenados lexicograficamente. */
    fun buildDeterministicChatId(uidA: String, uidB: String): String {
        val cleanA = uidA.trim()
        val cleanB = uidB.trim()
        require(cleanA.isNotEmpty() && cleanB.isNotEmpty()) { "Participant UIDs cannot be blank." }
        return if (cleanA <= cleanB) "${cleanA}_$cleanB" else "${cleanB}_$cleanA"
    }

    private fun buildRivalCallout(
        safePoints: Int,
        userEntry: RankingEntry?,
        entries: List<RankingEntry>
    ): String {
        if (userEntry == null) {
            return if (safePoints == 0) {
                "Registre um treino para pontuar e entrar na temporada!"
            } else {
                "Continue somando pontos para subir na classificação do mês."
            }
        }
        if (userEntry.position == 1 && userEntry.points > 0) {
            return "Você lidera a classificação! Mantenha a constância para defender o #1."
        }
        if (userEntry.points <= 0) {
            return "Registre seu próximo treino para ganhar posições no ranking!"
        }
        val rival = entries
            .filter { it.position < userEntry.position }
            .maxByOrNull { it.position }
            ?: return "Continue treinando para subir na classificação!"

        val delta = (rival.points - userEntry.points + 1).coerceAtLeast(1)
        val handle = if (rival.username.isNotBlank()) "@${rival.username}" else rival.displayName
        return "Faltam $delta pts para ultrapassar $handle (#${rival.position})."
    }
}
