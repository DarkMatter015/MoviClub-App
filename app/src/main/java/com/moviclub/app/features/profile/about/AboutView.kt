package com.moviclub.app.features.profile.about

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.designsystem.components.MoviClubLogo
import com.moviclub.app.core.domain.GameRules
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.theme.MoviClubTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutView(
    versionName: String,
    versionCode: Int,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        text = "Ajuda e Sobre",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            AboutHeaderCard(versionName = versionName, versionCode = versionCode)

            AboutInfoCard(
                eyebrow = "PONTUAÇÃO",
                title = "Como seus pontos são calculados"
            ) {
                Text(
                    text = "Pontos = ((MinAtivos × 10) + (DistKm × 25) + (Intensidade × 5)) × Peso",
                    style = MoviClubTheme.telemetry.small,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(12.dp)
                )
                Text(
                    text = "Treinos válidos precisam atingir a duração mínima de ${GameRules.MINIMUM_WORKOUT_SECONDS / 60} minutos. Passos são exibidos como telemetria informativa para evitar dupla contagem.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AboutInfoCard(
                eyebrow = "MODALIDADES",
                title = "Pesos e sensores utilizados"
            ) {
                val modalityDetails = listOf(
                    Triple(Modality.WALKING, "${GameRules.WALKING_MULTIPLIER}x", "GPS • Passos • Acelerômetro"),
                    Triple(Modality.GYM, "${GameRules.GYM_MULTIPLIER}x", "Acelerômetro • Timer (sem distância)"),
                    Triple(Modality.RUNNING, "${GameRules.RUNNING_MULTIPLIER}x", "GPS • Passos • Acelerômetro")
                )
                modalityDetails.forEachIndexed { index, (modality, weight, sensors) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = modality.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = sensors,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = weight,
                            style = MoviClubTheme.telemetry.medium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .background(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = CircleShape
                                )
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                    if (index < modalityDetails.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    }
                }
            }

            AboutInfoCard(
                eyebrow = "LIGAS MENSAIS",
                title = "Faixas de classificação"
            ) {
                val leagueTiers = listOf(
                    League.BRONZE to "0 – ${GameRules.BRONZE_MAX_POINTS} pts",
                    League.SILVER to "${GameRules.SILVER_MIN_POINTS} – 1.499 pts",
                    League.GOLD to "1.500 – 2.999 pts",
                    League.DIAMOND to "3.000+ pts"
                )
                leagueTiers.forEachIndexed { index, (league, range) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Liga ${league.displayName}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = range,
                            style = MoviClubTheme.telemetry.small,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (index < leagueTiers.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    }
                }
                Text(
                    text = "A pontuação mensal zera automaticamente a cada virada de mês, preservando seu histórico mensal e a Nota do Perfil.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AboutInfoCard(
                eyebrow = "EVOLUÇÃO & BÔNUS",
                title = "Níveis por modalidade e meta semanal"
            ) {
                RuleBulletRow(
                    badge = "${GameRules.XP_PER_LEVEL} XP",
                    title = "Níveis por modalidade",
                    description = "Cada ponto ganho em treino soma XP na respectiva modalidade. A cada ${GameRules.XP_PER_LEVEL} XP você sobe de nível."
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                RuleBulletRow(
                    badge = "+${GameRules.WEEKLY_GOAL_BONUS_POINTS} pts",
                    title = "Bônus da meta semanal",
                    description = "Concedido no máximo 1 vez por semana (segunda a domingo) ao atingir 100% da meta. Soma nos rankings mensais e de grupos, sem alterar XP de modalidade."
                )
            }

            AboutInfoCard(
                eyebrow = "REPUTAÇÃO (0–100)",
                title = "Fórmula da Nota do Perfil"
            ) {
                Text(
                    text = "Calculada exclusivamente sobre os treinos concluídos nos últimos ${GameRules.PROFILE_SCORE_WINDOW_DAYS} dias corridos:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                RuleBulletRow(
                    badge = "${GameRules.PROFILE_SCORE_CONSISTENCY_WEIGHT.toInt()}%",
                    title = "Constância",
                    description = "Dias distintos com treino ÷ ${GameRules.PROFILE_SCORE_TARGET_ACTIVE_DAYS.toInt()} dias (~4x/semana), limitado a 100%."
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                RuleBulletRow(
                    badge = "${GameRules.PROFILE_SCORE_INTENSITY_WEIGHT.toInt()}%",
                    title = "Intensidade",
                    description = "Média de pontos por treino nos últimos 30 dias ÷ ${GameRules.PROFILE_SCORE_REFERENCE_AVG_POINTS.toInt()} pts, limitado a 100%."
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun AboutHeaderCard(
    versionName: String,
    versionCode: Int
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            MoviClubLogo(size = 68.dp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "MoviClub",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Seu clube em constante movimento.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Versão $versionName ($versionCode)",
                    style = MoviClubTheme.telemetry.small,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
private fun AboutInfoCard(
    eyebrow: String,
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = eyebrow,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            content()
        }
    }
}

@Composable
private fun RuleBulletRow(
    badge: String,
    title: String,
    description: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = badge,
            style = MoviClubTheme.telemetry.small,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .background(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(10.dp)
                )
                .padding(horizontal = 10.dp, vertical = 6.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 1200)
@Composable
private fun AboutViewPreview() {
    MoviClubTheme {
        AboutView(
            versionName = "1.0",
            versionCode = 1,
            onNavigateBack = {}
        )
    }
}
