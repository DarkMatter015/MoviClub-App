package com.moviclub.app.features.social.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.FeedFilter
import com.moviclub.app.core.domain.model.FeedPost
import com.moviclub.app.core.domain.model.FeedReactionType

/**
 * Conteúdo da aba Feed com pull-to-refresh, filtros (`ALL`/`FRIENDS`), botão de nova postagem
 * e lista paginada localmente dos cards de treino.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedTabContent(
    posts: List<FeedPost>,
    selectedFilter: FeedFilter,
    isRefreshing: Boolean,
    isOnline: Boolean,
    onSelectFilter: (FeedFilter) -> Unit,
    onRefresh: () -> Unit,
    onCreatePostClick: () -> Unit,
    onReactionClick: (postId: String, reaction: FeedReactionType) -> Unit,
    modifier: Modifier = Modifier
) {
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "feed_controls") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FeedFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { onSelectFilter(filter) },
                                label = { Text(filter.label) },
                                shape = CircleShape,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }

                    Button(
                        onClick = onCreatePostClick,
                        enabled = isOnline,
                        shape = CircleShape,
                        modifier = Modifier.height(42.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddAPhoto,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text("Postar treino")
                    }
                }
            }

            if (posts.isEmpty()) {
                item(key = "feed_empty") {
                    SocialCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "FEED DA COMUNIDADE",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = if (selectedFilter == FeedFilter.FRIENDS) {
                                "Nenhum treino publicado pelos seus amigos ainda."
                            } else {
                                "Nenhuma postagem no feed ainda."
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Conclua um treino ou toque em \"Postar treino\" para compartilhar seu card com foto opcional.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(
                    items = posts,
                    key = { it.id }
                ) { post ->
                    FeedPostCard(
                        post = post,
                        isOnline = isOnline,
                        onReactionClick = { reaction -> onReactionClick(post.id, reaction) }
                    )
                }
            }
        }
    }
}
