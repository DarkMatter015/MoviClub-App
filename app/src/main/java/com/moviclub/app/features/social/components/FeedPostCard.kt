package com.moviclub.app.features.social.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.designsystem.components.CompactReactionBadge
import com.moviclub.app.core.designsystem.components.ReactionOption
import com.moviclub.app.core.designsystem.components.UserAvatar
import com.moviclub.app.core.designsystem.components.WhatsAppReactionPopup
import com.moviclub.app.core.domain.model.FeedPost
import com.moviclub.app.core.domain.model.FeedReactionType
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.PostAchievementBadge
import com.moviclub.app.core.domain.model.PostVisibility
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.core.util.WorkoutPhotoCompressor
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.max

private val PtBrLocale: Locale = Locale.forLanguageTag("pt-BR")

/**
 * Card de publicação do Feed social.
 *
 * Decodifica foto opcional em Base64, exibe telemetria adaptada à modalidade
 * (`RUNNING`, `WALKING` ou `GYM`), badges de conquista e seletor de reação única
 * estilo WhatsApp acionável por toque no badge ou long-press no card.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun FeedPostCard(
    post: FeedPost,
    isOnline: Boolean,
    onReactionClick: (FeedReactionType) -> Unit,
    modifier: Modifier = Modifier,
    showReactionBar: Boolean = true
) {
    // Memoriza a decodificação por id+payload para evitar reprocessamento em recomposições da LazyColumn.
    val photoBitmap = remember(post.id, post.photoBase64) {
        post.photoBase64?.let { base64 ->
            WorkoutPhotoCompressor.decodeBase64ToImageBitmap(post.id, base64)
        }
    }
    var showReactionPopup by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val cardShape = RoundedCornerShape(20.dp)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .combinedClickable(
                enabled = showReactionBar && isOnline,
                onClick = {},
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    showReactionPopup = true
                }
            ),
        shape = cardShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header: Avatar, Name, @username, relative time, League + Visibility
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        displayName = post.authorDisplayName,
                        photoUrl = post.authorPhotoUrl,
                        size = 44.dp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = post.authorDisplayName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (post.authorUsername.isNotBlank()) {
                                Text(
                                    text = "@${post.authorUsername}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "•",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = formatRelativeTime(post.createdAtMillis),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LeagueMiniBadge(league = post.authorLeague)
                    VisibilityChip(visibility = post.visibility)
                }
            }

            // Optional Camera Photo
            if (photoBitmap != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Image(
                        bitmap = photoBitmap,
                        contentDescription = "Foto do treino de ${post.authorDisplayName}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                }
            }

            // Modality-Rich Workout Summary & Telemetry Strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = modalityIcon(post.modality),
                                    contentDescription = post.modality.displayName,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = post.modality.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (post.modality == Modality.GYM) {
                                    val gymSubtitle = post.routineName?.takeIf { it.isNotBlank() }
                                        ?: if (post.exercisesCount > 0) "${post.exercisesCount} exercícios" else null
                                    if (gymSubtitle != null) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                        ) {
                                            Text(
                                                text = gymSubtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "+${post.points} PTS",
                                style = MoviClubTheme.telemetry.medium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            if (post.effectiveStreak > 0) {
                                Text(
                                    text = "🔥 ${post.effectiveStreak}d",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    ModalityTelemetryGrid(post = post)
                }
            }

            // Achievement Badges
            if (post.badges.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    post.badges.forEach { badge ->
                        Surface(
                            shape = CircleShape,
                            color = if (badge == PostAchievementBadge.WEEKLY_GOAL_BONUS) {
                                MoviClubTheme.colors.successContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            }
                        ) {
                            Text(
                                text = badge.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (badge == PostAchievementBadge.WEEKLY_GOAL_BONUS) {
                                    MoviClubTheme.colors.success
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Optional Caption
            if (post.caption.isNotBlank()) {
                Text(
                    text = post.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Corner WhatsApp-style Reaction Badge + Anchored Popup
            if (showReactionBar) {
                val sortedEmojis = remember(post.reactionCounts) {
                    post.reactionCounts.entries
                        .filter { it.value > 0 }
                        .sortedByDescending { it.value }
                        .map { it.key.emoji }
                }
                val totalCount = remember(post.reactionCounts) {
                    post.reactionCounts.values.sum()
                }
                val reactionOptions = remember {
                    FeedReactionType.entries.map { ReactionOption(it.emoji, it.accessibilityLabel) }
                }
                val density = LocalDensity.current
                val popupOffsetY = remember(density) { with(density) { (-54).dp.roundToPx() } }

                Box(modifier = Modifier.align(Alignment.End)) {
                    CompactReactionBadge(
                        activeEmojis = sortedEmojis,
                        totalCount = totalCount,
                        hasUserReacted = post.currentUserReaction != null,
                        enabled = isOnline,
                        onClick = {
                            if (isOnline) {
                                showReactionPopup = true
                            }
                        }
                    )
                    WhatsAppReactionPopup(
                        expanded = showReactionPopup,
                        options = reactionOptions,
                        selectedEmoji = post.currentUserReaction?.emoji,
                        onSelect = { option ->
                            showReactionPopup = false
                            FeedReactionType.entries
                                .firstOrNull { it.emoji == option.emoji }
                                ?.let(onReactionClick)
                        },
                        onDismissRequest = { showReactionPopup = false },
                        alignment = Alignment.TopEnd,
                        offset = IntOffset(0, popupOffsetY)
                    )
                }
            }
        }
    }
}

/** Grade 2x2 de métricas resumidas variando conforme a modalidade do treino publicado. */
@Composable
private fun ModalityTelemetryGrid(post: FeedPost) {
    val metrics: List<Pair<String, String>> = when (post.modality) {
        Modality.RUNNING -> listOf(
            "Tempo" to formatDurationMetric(post.activeDurationSec),
            "Distância" to formatDistanceMetric(post.distanceMeters),
            "Pace" to formatPaceMetric(post.averagePaceSecPerKm),
            "Calorias" to formatCaloriesMetric(post.caloriesKcal)
        )

        Modality.WALKING -> listOf(
            "Tempo" to formatDurationMetric(post.activeDurationSec),
            "Distância" to formatDistanceMetric(post.distanceMeters),
            "Passos" to formatStepsMetric(post.steps),
            "Calorias" to formatCaloriesMetric(post.caloriesKcal)
        )

        Modality.GYM -> listOf(
            "Peso total" to formatCompactVolume(post.totalVolumeKg),
            "Séries" to formatSetsMetric(post.completedSetsCount),
            "Calorias" to formatCaloriesMetric(post.caloriesKcal),
            "Tempo" to formatDurationMetric(post.activeDurationSec)
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TelemetryStatPill(
                label = metrics[0].first,
                value = metrics[0].second,
                modifier = Modifier.weight(1f)
            )
            TelemetryStatPill(
                label = metrics[1].first,
                value = metrics[1].second,
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TelemetryStatPill(
                label = metrics[2].first,
                value = metrics[2].second,
                modifier = Modifier.weight(1f)
            )
            TelemetryStatPill(
                label = metrics[3].first,
                value = metrics[3].second,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun TelemetryStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MoviClubTheme.telemetry.small,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LeagueMiniBadge(
    league: League,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MoviClubTheme.colors.warningContainer
    ) {
        Text(
            text = league.displayName.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MoviClubTheme.colors.warning,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun VisibilityChip(visibility: PostVisibility) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (visibility == PostVisibility.PUBLIC) Icons.Outlined.Public else Icons.Outlined.Group,
            contentDescription = visibility.label,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = visibility.label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun modalityIcon(modality: Modality) = when (modality) {
    Modality.WALKING -> Icons.AutoMirrored.Outlined.DirectionsWalk
    Modality.RUNNING -> Icons.AutoMirrored.Outlined.DirectionsRun
    Modality.GYM -> Icons.Outlined.FitnessCenter
}

fun formatWorkoutSubtitle(
    modality: Modality,
    durationSec: Long,
    distanceMeters: Double
): String {
    val totalMinutes = max(1L, durationSec / 60L)
    val durationText = if (totalMinutes >= 60L) {
        val h = totalMinutes / 60L
        val m = totalMinutes % 60L
        "${h}h ${m}min"
    } else {
        "${totalMinutes} min"
    }
    return if (modality.usesLocation && distanceMeters >= 100.0) {
        val km = String.format(PtBrLocale, "%.2f km", distanceMeters / 1000.0)
        "$durationText  •  $km"
    } else {
        durationText
    }
}

private fun formatDurationMetric(durationSec: Long): String {
    val totalMinutes = max(1L, durationSec / 60L)
    return if (totalMinutes >= 60L) {
        val h = totalMinutes / 60L
        val m = totalMinutes % 60L
        "${h}h ${m}min"
    } else {
        "$totalMinutes min"
    }
}

private fun formatDistanceMetric(distanceMeters: Double): String =
    String.format(PtBrLocale, "%.2f km", distanceMeters.coerceAtLeast(0.0) / 1000.0)

private fun formatPaceMetric(paceSecPerKm: Int?): String {
    if (paceSecPerKm == null || paceSecPerKm <= 0) return "-:--"
    val min = paceSecPerKm / 60
    val sec = paceSecPerKm % 60
    return String.format(Locale.US, "%d:%02d /km", min, sec)
}

private fun formatCaloriesMetric(caloriesKcal: Int): String =
    if (caloriesKcal > 0) "$caloriesKcal kcal" else "--"

private fun formatStepsMetric(steps: Int): String =
    if (steps > 0) NumberFormat.getIntegerInstance(PtBrLocale).format(steps) else "--"

private fun formatCompactVolume(totalVolumeKg: Double): String =
    when {
        totalVolumeKg <= 0.0 -> "--"
        totalVolumeKg >= 1000.0 -> "${String.format(PtBrLocale, "%,.0f", totalVolumeKg)} kg"
        totalVolumeKg % 1.0 == 0.0 -> "${totalVolumeKg.toInt()} kg"
        else -> "${String.format(PtBrLocale, "%.1f", totalVolumeKg)} kg"
    }

private fun formatSetsMetric(completedSetsCount: Int): String =
    if (completedSetsCount > 0) completedSetsCount.toString() else "--"

private fun formatRelativeTime(createdAtMillis: Long): String {
    val diffMinutes = ((System.currentTimeMillis() - createdAtMillis) / 60_000L).coerceAtLeast(0L)
    return when {
        diffMinutes < 1L -> "agora"
        diffMinutes < 60L -> "há ${diffMinutes}m"
        diffMinutes < 24 * 60L -> "há ${diffMinutes / 60L}h"
        else -> "há ${diffMinutes / (24 * 60L)}d"
    }
}

@Preview(showBackground = true)
@Composable
private fun FeedPostCardRunningPreview() {
    MoviClubTheme {
        FeedPostCard(
            post = FeedPost(
                id = "p1",
                authorUid = "u1",
                authorDisplayName = "Valber Sales",
                authorUsername = "valber",
                authorPhotoUrl = null,
                authorLeague = League.GOLD,
                workoutId = "w1",
                modality = Modality.RUNNING,
                activeDurationSec = 46 * 60L,
                distanceMeters = 6_450.0,
                caloriesKcal = 420,
                steps = 7_120,
                averagePaceSecPerKm = 312,
                points = 340,
                weeklyBonusAwarded = 100,
                effectiveStreak = 6,
                caption = "Treino forte hoje cedo para fechar a meta semanal!",
                photoBase64 = null,
                visibility = PostVisibility.PUBLIC,
                badges = listOf(
                    PostAchievementBadge.WEEKLY_GOAL_BONUS,
                    PostAchievementBadge.STREAK_5_PLUS,
                    PostAchievementBadge.DISTANCE_5K
                ),
                reactionCounts = mapOf(
                    FeedReactionType.FIRE to 4,
                    FeedReactionType.MUSCLE to 2
                ),
                currentUserReaction = FeedReactionType.FIRE,
                createdAtMillis = System.currentTimeMillis() - 18 * 60_000L
            ),
            isOnline = true,
            onReactionClick = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun FeedPostCardGymPreview() {
    MoviClubTheme {
        FeedPostCard(
            post = FeedPost(
                id = "p2",
                authorUid = "u2",
                authorDisplayName = "Ana Silva",
                authorUsername = "ana_fit",
                authorPhotoUrl = null,
                authorLeague = League.DIAMOND,
                workoutId = "w2",
                modality = Modality.GYM,
                activeDurationSec = 52 * 60L,
                distanceMeters = 0.0,
                caloriesKcal = 260,
                totalVolumeKg = 4_200.0,
                completedSetsCount = 18,
                exercisesCount = 6,
                routineName = "Treino A — Peito & Tríceps",
                points = 290,
                weeklyBonusAwarded = 0,
                effectiveStreak = 9,
                caption = "Carga subiu bem hoje!",
                photoBase64 = null,
                visibility = PostVisibility.FRIENDS,
                badges = listOf(PostAchievementBadge.HIGH_SCORE_SESSION),
                reactionCounts = emptyMap(),
                currentUserReaction = null,
                createdAtMillis = System.currentTimeMillis() - 45 * 60_000L
            ),
            isOnline = true,
            onReactionClick = {}
        )
    }
}
