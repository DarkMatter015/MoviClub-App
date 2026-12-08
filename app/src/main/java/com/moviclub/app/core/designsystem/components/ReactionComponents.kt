package com.moviclub.app.core.designsystem.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddReaction
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.moviclub.app.core.theme.MoviClubTheme

data class ReactionOption(
    val emoji: String,
    val contentDescription: String
)

@Composable
fun WhatsAppReactionPopup(
    expanded: Boolean,
    options: List<ReactionOption>,
    selectedEmoji: String?,
    onSelect: (ReactionOption) -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.TopEnd,
    offset: IntOffset = IntOffset.Zero
) {
    if (!expanded) return

    Popup(
        alignment = alignment,
        offset = offset,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true)
    ) {
        val visibleState = remember { MutableTransitionState(false) }.apply {
            targetState = true
        }
        AnimatedVisibility(
            visibleState = visibleState,
            enter = scaleIn(
                initialScale = 0.82f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(),
            exit = fadeOut()
        ) {
            WhatsAppReactionBarContent(
                options = options,
                selectedEmoji = selectedEmoji,
                onSelect = onSelect,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun WhatsAppReactionBarContent(
    options: List<ReactionOption>,
    selectedEmoji: String?,
    onSelect: (ReactionOption) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { option ->
                val isSelected = selectedEmoji == option.emoji
                val bgColor = if (isSelected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                }
                val itemModifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(bgColor)
                    .then(
                        if (isSelected) {
                            Modifier.border(
                                width = 1.5.dp,
                                color = MaterialTheme.colorScheme.secondary,
                                shape = CircleShape
                            )
                        } else {
                            Modifier
                        }
                    )
                    .clickable(
                        role = Role.Button,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(option)
                        }
                    )
                    .semantics {
                        contentDescription = option.contentDescription
                    }

                Box(
                    modifier = itemModifier,
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = option.emoji,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }
}

@Composable
fun CompactReactionBadge(
    activeEmojis: List<String>,
    totalCount: Int,
    hasUserReacted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showEmptyPlaceholder: Boolean = true
) {
    if (totalCount <= 0 && !showEmptyPlaceholder) return

    val containerColor = if (hasUserReacted && totalCount > 0) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val borderColor = if (hasUserReacted && totalCount > 0) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.outline
    }
    val contentColor = if (hasUserReacted && totalCount > 0) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        modifier = modifier
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        if (totalCount > 0 && activeEmojis.isNotEmpty()) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = activeEmojis.take(3).joinToString(separator = ""),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = totalCount.toString(),
                    style = MoviClubTheme.telemetry.small,
                    color = contentColor
                )
            }
        } else {
            Box(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.AddReaction,
                    contentDescription = "Reagir",
                    tint = contentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun WhatsAppReactionBarPreview() {
    MoviClubTheme {
        WhatsAppReactionBarContent(
            options = listOf(
                ReactionOption("🔥", "Fogo"),
                ReactionOption("💪", "Força"),
                ReactionOption("👏", "Palmas"),
                ReactionOption("❤️", "Amei"),
                ReactionOption("🏆", "Troféu"),
                ReactionOption("⚡", "Energia"),
                ReactionOption("😂", "Risada"),
                ReactionOption("👍", "Curti")
            ),
            selectedEmoji = "🔥",
            onSelect = {},
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CompactReactionBadgePreview() {
    MoviClubTheme {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CompactReactionBadge(
                activeEmojis = listOf("🔥", "💪", "👏"),
                totalCount = 6,
                hasUserReacted = true,
                onClick = {}
            )
            CompactReactionBadge(
                activeEmojis = listOf("❤️"),
                totalCount = 1,
                hasUserReacted = false,
                onClick = {}
            )
            CompactReactionBadge(
                activeEmojis = emptyList(),
                totalCount = 0,
                hasUserReacted = false,
                onClick = {}
            )
        }
    }
}
