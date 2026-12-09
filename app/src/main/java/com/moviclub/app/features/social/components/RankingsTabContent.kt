package com.moviclub.app.features.social.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.designsystem.components.UserAvatar
import com.moviclub.app.core.domain.model.LeagueProgressSummary
import com.moviclub.app.core.domain.model.RankingEntry
import com.moviclub.app.core.domain.model.RankingScope
import com.moviclub.app.core.domain.model.SocialGroup
import com.moviclub.app.core.domain.model.WeeklyGoalType
import com.moviclub.app.core.theme.MoviClubTheme

/**
 * Conteúdo da aba Rankings & Grupos.
 *
 * Alterna entre escopos de ranking (`MY_LEAGUE`, `GLOBAL`, `FRIENDS`) e a seção de `GROUPS`.
 * Quando o usuário está fora do pódio (posição > 3) e sua linha sai da viewport da lista,
 * fixa uma barra flutuante no rodapé com sua posição e pontuação atual.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RankingsTabContent(
    selectedScope: RankingScope,
    entries: List<RankingEntry>,
    leagueSummary: LeagueProgressSummary,
    effectiveStreak: Int,
    weeklyGoalType: WeeklyGoalType,
    weeklyGoalTarget: Int,
    weeklyCurrentProgress: Int,
    currentUid: String,
    myGroups: List<SocialGroup>,
    publicGroups: List<SocialGroup>,
    publicGroupQuery: String,
    isRefreshing: Boolean,
    isOnline: Boolean,
    busyActionIds: Set<String>,
    onSelectScope: (RankingScope) -> Unit,
    onRefresh: () -> Unit,
    onOpenMonthlyHistory: () -> Unit,
    onCreateGroupClick: () -> Unit,
    onJoinByCodeClick: () -> Unit,
    onPublicGroupQueryChanged: (String) -> Unit,
    onJoinPublicGroupClick: (String) -> Unit,
    onOpenGroupDetailClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val currentUserEntry = remember(entries, currentUid) {
        entries.firstOrNull { it.uid == currentUid }
    }
    // Exibe barra fixa no rodapé quando o usuário está abaixo do top 3 e fora da área visível.
    val showStickyUserRow by remember(listState, entries, currentUid, selectedScope) {
        derivedStateOf {
            if (selectedScope == RankingScope.GROUPS) return@derivedStateOf false
            val userEntry = entries.firstOrNull { it.uid == currentUid } ?: return@derivedStateOf false
            if (userEntry.position <= 3) return@derivedStateOf false
            val visibleKeys = listState.layoutInfo.visibleItemsInfo.map { it.key }
            "rank_${userEntry.uid}" !in visibleKeys
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 14.dp,
                    bottom = if (showStickyUserRow) 84.dp else 20.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item(key = "ranking_scope_chips") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RankingScope.entries.forEach { scope ->
                            FilterChip(
                                selected = selectedScope == scope,
                                onClick = { onSelectScope(scope) },
                                label = { Text(scope.label) },
                                shape = CircleShape,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }

                if (selectedScope == RankingScope.GROUPS) {
                    groupsSectionItems(
                        myGroups = myGroups,
                        publicGroups = publicGroups,
                        publicGroupQuery = publicGroupQuery,
                        isOnline = isOnline,
                        busyActionIds = busyActionIds,
                        onCreateGroupClick = onCreateGroupClick,
                        onJoinByCodeClick = onJoinByCodeClick,
                        onPublicGroupQueryChanged = onPublicGroupQueryChanged,
                        onJoinPublicGroupClick = onJoinPublicGroupClick,
                        onOpenGroupDetailClick = onOpenGroupDetailClick
                    )
                } else {
                    item(key = "monthly_cycle_banner") {
                        MonthlyCycleBanner(
                            monthDisplayTitle = leagueSummary.monthDisplayTitle,
                            daysUntilReset = leagueSummary.daysUntilMonthlyReset,
                            onOpenHistory = onOpenMonthlyHistory
                        )
                    }

                    item(key = "league_progress_card") {
                        LeagueProgressCard(
                            summary = leagueSummary,
                            effectiveStreak = effectiveStreak,
                            weeklyGoalType = weeklyGoalType,
                            weeklyGoalTarget = weeklyGoalTarget,
                            weeklyCurrentProgress = weeklyCurrentProgress
                        )
                    }

                    if (entries.isEmpty()) {
                        item(key = "ranking_empty") {
                            SocialCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "CLASSIFICAÇÃO ABERTA",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text(
                                    text = "Ainda não há pontuação neste recorte.",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Treinos concluídos contam automaticamente para o ranking, mesmo sem postagem no feed.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        item(key = "ranking_podium") {
                            RankingPodiumSection(
                                topEntries = entries.take(3),
                                currentUid = currentUid
                            )
                        }

                        val remaining = entries.drop(3)
                        items(
                            items = remaining,
                            key = { "rank_${it.uid}" }
                        ) { entry ->
                            RankingListRow(
                                entry = entry,
                                isCurrentUser = entry.uid == currentUid
                            )
                        }
                    }
                }
            }
        }

        if (showStickyUserRow && currentUserEntry != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
            ) {
                RankingListRowContent(
                    entry = currentUserEntry,
                    isCurrentUser = true
                )
            }
        }
    }
}

@Composable
private fun MonthlyCycleBanner(
    monthDisplayTitle: String,
    daysUntilReset: Int,
    onOpenHistory: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = monthDisplayTitle.ifBlank { "Ciclo Mensal" },
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = if (daysUntilReset == 1) {
                        "Zera hoje à meia-noite"
                    } else {
                        "Zera em $daysUntilReset dias"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onOpenHistory) {
                Text(
                    text = "Histórico",
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun RankingListRow(
    entry: RankingEntry,
    isCurrentUser: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isCurrentUser) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (isCurrentUser) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        RankingListRowContent(entry = entry, isCurrentUser = isCurrentUser)
    }
}

@Composable
private fun RankingListRowContent(
    entry: RankingEntry,
    isCurrentUser: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "#${entry.position}",
                style = MoviClubTheme.telemetry.medium,
                color = MaterialTheme.colorScheme.secondary
            )
            UserAvatar(
                displayName = entry.displayName,
                photoUrl = entry.photoUrl,
                size = 38.dp
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isCurrentUser) "${entry.displayName} (Você)" else entry.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${entry.workoutsCount} treinos • ${entry.league.displayName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Text(
            text = "${entry.points} pts",
            style = MoviClubTheme.telemetry.medium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
