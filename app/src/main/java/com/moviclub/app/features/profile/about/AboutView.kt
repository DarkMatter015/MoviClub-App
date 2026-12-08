package com.moviclub.app.features.profile.about

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.profile.components.ProfileSubScreenScaffold
import java.util.Locale

@Composable
fun AboutView(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    ProfileSubScreenScaffold(
        title = "Ajuda e Sobre",
        onNavigateBack = onNavigateBack,
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AppIdentityCard()
            ScoringFormulaCard()
            ModalityWeightsCard()
            LeaguesCard()
            ProfileScoreExplanationCard()
        }
    }
}

@Composable
private fun AppIdentityCard(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "MOVICLUB • VERSÃO 1.0",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Seu clube em constante movimento",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Text(
                text = "Transforme caminhadas, corridas e treinos de academia em pontos, " +
                    "ofensivas, ligas mensais e rankings com amigos — mesmo offline.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
            )
        }
    }
}

@Composable
private fun ScoringFormulaCard(modifier: Modifier = Modifier) {
    AboutSectionCard(title = "Fórmula de Pontuação", modifier = modifier) {
        Text(
            text = "Pontos = round((MinAtivos × 10 + DistKm × 25 + Intensidade × 5) × Peso)",
            style = MoviClubTheme.telemetry.medium,
            color = MaterialTheme.colorScheme.secondary
        )
        Text(
            text = "Na modalidade Academia a distância é zero, mas o peso 1.3× somado ao tempo ativo " +
                "e à intensidade média medida pelo acelerômetro equilibra a disputa.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Validação mínima: apenas treinos com duração igual ou superior a 5 minutos " +
                "(1 minuto em build de testes) contabilizam para streak, metas e ranking.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ModalityWeightsCard(modifier: Modifier = Modifier) {
    AboutSectionCard(title = "Pesos por Modalidade", modifier = modifier) {
        Modality.entries.forEachIndexed { index, modality ->
            val sensorsText = if (modality.usesLocation) {
                "GPS + Passos + Acelerômetro"
            } else {
                "Acelerômetro + Timer Ativo"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(modality.displayName, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = sensorsText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = String.format(Locale.US, "%.1f×", modality.multiplier),
                    style = MoviClubTheme.telemetry.medium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            if (index < Modality.entries.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

@Composable
private fun LeaguesCard(modifier: Modifier = Modifier) {
    AboutSectionCard(title = "Ligas Mensais", modifier = modifier) {
        League.entries.forEachIndexed { index, league ->
            val range = league.maxPoints?.let { "${league.minPoints} – $it pts" }
                ?: "${league.minPoints}+ pts"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Liga ${league.displayName}", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = range,
                    style = MoviClubTheme.telemetry.medium,
                    color = MoviClubTheme.colors.warning
                )
            }
            if (index < League.entries.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }
        Text(
            text = "O ranking mensal recomeça automaticamente a cada mês, preservando seu histórico anterior.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ProfileScoreExplanationCard(modifier: Modifier = Modifier) {
    AboutSectionCard(title = "Nota do Perfil (0 a 100)", modifier = modifier) {
        Text(
            text = "Média ponderada dos últimos 30 dias combinando frequência de dias ativos (60%) " +
                "e intensidade média dos treinos (40%). Diferente do ranking mensal, ela nunca zera " +
                "na virada do mês.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AboutSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Preview(showBackground = true, heightDp = 1100)
@Composable
private fun AboutViewPreview() {
    MoviClubTheme {
        AboutView(onNavigateBack = {})
    }
}
