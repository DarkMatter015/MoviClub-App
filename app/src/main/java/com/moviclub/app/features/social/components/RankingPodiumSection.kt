package com.moviclub.app.features.social.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.designsystem.components.UserAvatar
import com.moviclub.app.core.domain.model.RankingEntry
import com.moviclub.app.core.theme.MoviClubTheme

/** Seção de pódio do ranking exibindo os 3 primeiros colocados na ordem visual `#2`, `#1`, `#3`. */
@Composable
fun RankingPodiumSection(
    topEntries: List<RankingEntry>,
    currentUid: String,
    modifier: Modifier = Modifier
) {
    if (topEntries.isEmpty()) return

    val first = topEntries.getOrNull(0)
    val second = topEntries.getOrNull(1)
    val third = topEntries.getOrNull(2)

    val ordered = listOfNotNull(second, first, third)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        ordered.forEach { entry ->
            val isFirst = entry.position == 1
            val isCurrentUser = entry.uid == currentUid
            PodiumCard(
                entry = entry,
                isFirst = isFirst,
                isCurrentUser = isCurrentUser,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PodiumCard(
    entry: RankingEntry,
    isFirst: Boolean,
    isCurrentUser: Boolean,
    modifier: Modifier = Modifier
) {
    val containerColor = when {
        isCurrentUser -> MaterialTheme.colorScheme.secondaryContainer
        isFirst -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surface
    }
    val contentColor = when {
        isCurrentUser -> MaterialTheme.colorScheme.onSecondaryContainer
        isFirst -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = when {
        isCurrentUser -> MaterialTheme.colorScheme.secondary
        isFirst -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, borderColor),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = if (isFirst) 16.dp else 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isFirst && !isCurrentUser) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            ) {
                Text(
                    text = "#${entry.position}",
                    style = MoviClubTheme.telemetry.small,
                    fontWeight = FontWeight.Bold,
                    color = if (isFirst && !isCurrentUser) {
                        MaterialTheme.colorScheme.onSecondary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }

            UserAvatar(
                displayName = entry.displayName,
                photoUrl = entry.photoUrl,
                size = if (isFirst) 52.dp else 44.dp
            )

            Text(
                text = entry.displayName.split(" ").firstOrNull().orEmpty().ifBlank { entry.displayName },
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "${entry.points} pts",
                style = MoviClubTheme.telemetry.small,
                color = if (isFirst && !isCurrentUser) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    contentColor
                }
            )
        }
    }
}
