package com.moviclub.app.features.training.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.ModalityProgress
import com.moviclub.app.core.theme.MoviClubTheme

/**
 * Card selecionável de modalidade com nível atual, barra de progresso de XP,
 * multiplicador de pontuação e ícones dos sensores utilizados.
 */
@Composable
fun ModalityLevelCard(
    progress: ModalityProgress,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val modality = progress.modality
    Card(
        onClick = onClick,
        modifier = modifier.semantics {
            // Expõe semântica de seleção única para leitores de tela (TalkBack).
            selected = isSelected
            role = Role.RadioButton
        },
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = modality.icon,
                    contentDescription = null,
                    tint = if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "PESO ${modality.weightLabel()}",
                    style = MoviClubTheme.telemetry.small,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Text(modality.displayName, style = MaterialTheme.typography.titleLarge)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = if (progress.level == 0) "Bloqueado" else "Nível ${progress.level}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${progress.xpIntoLevel}/${progress.xpForNextLevel} XP",
                    style = MoviClubTheme.telemetry.small,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            LinearProgressIndicator(
                progress = { progress.levelProgress },
                modifier = Modifier.fillMaxWidth().height(6.dp),
                color = MaterialTheme.colorScheme.secondary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round,
                gapSize = 0.dp,
                drawStopIndicator = {}
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                modality.sensors.forEach { sensor ->
                    Icon(
                        imageVector = sensor.icon,
                        contentDescription = sensor.label,
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 220)
@Composable
private fun ModalityLevelCardPreview() {
    MoviClubTheme {
        ModalityLevelCard(
            progress = ModalityProgress(
                modality = Modality.RUNNING,
                xp = 1720,
                level = 4,
                xpIntoLevel = 220,
                xpForNextLevel = 500,
                workoutsCount = 9
            ),
            isSelected = true,
            onClick = {},
            modifier = Modifier.padding(8.dp)
        )
    }
}
