package com.moviclub.app.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.hardware.ActiveWorkoutSession
import com.moviclub.app.core.theme.MoviClubTheme
import java.util.Locale

/**
 * Banner flutuante persistente exibido acima das telas principais quando há um treino ativo em
 * segundo plano, permitindo acompanhar tempo/pontos ao vivo e retornar rapidamente à gravação.
 */
@Composable
fun ActiveWorkoutBanner(
    session: ActiveWorkoutSession,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val modalityIcon = when (session.modality) {
        Modality.WALKING -> Icons.Outlined.DirectionsWalk
        Modality.RUNNING -> Icons.Outlined.DirectionsRun
        Modality.GYM -> Icons.Outlined.FitnessCenter
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = modalityIcon,
                    contentDescription = session.modality.displayName,
                    tint = MaterialTheme.colorScheme.onSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                if (session.isPaused) {
                                    MoviClubTheme.colors.warning
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                }
                            )
                    )
                    Text(
                        text = if (session.isPaused) "Pausado" else "Ao vivo",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (session.isPaused) {
                            MoviClubTheme.colors.warning
                        } else {
                            MaterialTheme.colorScheme.secondary
                        }
                    )
                    Text(
                        text = "• ${session.modality.displayName}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatBannerElapsed(session.activeDurationSec),
                        style = MoviClubTheme.telemetry.medium,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Text(
                        text = "+${session.estimatedPoints} pts",
                        style = MoviClubTheme.telemetry.small,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary
            ) {
                Text(
                    text = "Retomar",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }
    }
}

private fun formatBannerElapsed(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val hours = safe / 3600L
    val minutes = (safe % 3600L) / 60L
    val seconds = safe % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

@Preview(showBackground = true)
@Composable
private fun ActiveWorkoutBannerLivePreview() {
    MoviClubTheme {
        ActiveWorkoutBanner(
            session = ActiveWorkoutSession(
                workoutId = "preview-1",
                modality = Modality.RUNNING,
                elapsedSeconds = 1245L,
                activeDurationSec = 1245L,
                estimatedPoints = 186,
                isPaused = false
            ),
            onClick = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ActiveWorkoutBannerPausedPreview() {
    MoviClubTheme {
        ActiveWorkoutBanner(
            session = ActiveWorkoutSession(
                workoutId = "preview-2",
                modality = Modality.GYM,
                elapsedSeconds = 2140L,
                activeDurationSec = 1980L,
                estimatedPoints = 240,
                isPaused = true
            ),
            onClick = {}
        )
    }
}
