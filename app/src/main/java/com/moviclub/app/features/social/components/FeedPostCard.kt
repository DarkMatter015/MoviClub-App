package com.moviclub.app.features.social.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.DirectionsWalk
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.designsystem.components.UserAvatar
import com.moviclub.app.core.domain.model.FeedPost
import com.moviclub.app.core.domain.model.FeedReactionType
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.PostAchievementBadge
import com.moviclub.app.core.domain.model.PostVisibility
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.core.util.WorkoutPhotoCompressor
import java.util.Locale
import kotlin.math.max

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeedPostCard(
    post: FeedPost,
    isOnline: Boolean,
    onReactionClick: (FeedReactionType) -> Unit,
    modifier: Modifier = Modifier,
    showReactionBar: Boolean = true
) {
    val photoBitmap = remember(post.id, post.photoBase64) {
        post.photoBase64?.let { base64 ->
            WorkoutPhotoCompressor.decodeBase64ToImageBitmap(post.id, base64)
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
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

            // Optional Camera Photo integrated with workout stats overlay/footer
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

            // Workout Summary Metrics Strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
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
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = post.modality.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = formatWorkoutSubtitle(
                                    modality = post.modality,
                                    durationSec = post.activeDurationSec,
                                    distanceMeters = post.distanceMeters
                                ),
                                style = MoviClubTheme.telemetry.small,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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

            // Reaction Bar (likes/reactions only, no comments)
            if (showReactionBar) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FeedReactionType.entries.forEach { reaction ->
                        val count = post.reactionCounts[reaction] ?: 0
                        val selected = post.currentUserReaction == reaction
                        Surface(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(enabled = isOnline) { onReactionClick(reaction) },
                            shape = CircleShape,
                            color = if (selected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = if (selected) {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
                            } else {
                                BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = reaction.emoji, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = if (count > 0) count.toString() else reaction.label,
                                    style = if (count > 0) MoviClubTheme.telemetry.small else MaterialTheme.typography.labelMedium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }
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
    Modality.WALKING -> Icons.Outlined.DirectionsWalk
    Modality.RUNNING -> Icons.Outlined.DirectionsRun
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
        val km = String.format(Locale.getDefault(), "%.2f km", distanceMeters / 1000.0)
        "$durationText  •  $km"
    } else {
        durationText
    }
}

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
private fun FeedPostCardPreview() {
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
                    FeedReactionType.CLAP to 2
                ),
                currentUserReaction = FeedReactionType.FIRE,
                createdAtMillis = System.currentTimeMillis() - 18 * 60_000L
            ),
            isOnline = true,
            onReactionClick = {}
        )
    }
}
