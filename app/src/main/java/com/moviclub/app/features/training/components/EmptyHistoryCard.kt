package com.moviclub.app.features.training.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.theme.MoviClubTheme

/**
 * Exibido quando não há treinos para mostrar.
 * [hasNoWorkouts] = nenhum treino registrado; caso contrário, apenas o filtro atual está vazio.
 */
@Composable
fun EmptyHistoryCard(
    selectedModality: Modality,
    hasNoWorkouts: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (hasNoWorkouts) {
                Text(
                    "SEU PRÓXIMO TREINO COMEÇA AQUI",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text("Ainda sem atividades", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Complete seu primeiro treino de ${selectedModality.displayName.lowercase()} " +
                        "para desbloquear o Nível 1.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Text("Nenhum treino nesta categoria", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Troque o filtro ou comece um novo treino.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun EmptyHistoryCardPreview() {
    MoviClubTheme {
        EmptyHistoryCard(
            selectedModality = Modality.RUNNING,
            hasNoWorkouts = true,
            modifier = Modifier.padding(16.dp)
        )
    }
}
