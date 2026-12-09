package com.moviclub.app.features.social.post

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.PostVisibility
import com.moviclub.app.core.theme.MoviClubTheme
import com.moviclub.app.features.social.components.FeedPostCard
import com.moviclub.app.features.social.components.SocialOfflineBanner

/**
 * Tela de criação/compartilhamento de treino no Feed com seleção de treino ou presets de debug,
 * visibilidade (`Público`/`Amigos`), captura de foto pela câmera, legenda e prévia ao vivo do card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePostView(
    uiState: CreatePostUiState,
    snackbarHostState: SnackbarHostState,
    onAction: (CreatePostAction) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        text = if (uiState.isFromFinishedWorkout) {
                            "Compartilhar Treino"
                        } else {
                            "Nova Postagem"
                        },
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
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            if (!uiState.isOnline) {
                SocialOfflineBanner()
            }

            if (uiState.isFromFinishedWorkout) {
                Text(
                    text = "Treino finalizado! Deseja publicar esse card no Feed da comunidade?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (uiState.availableWorkouts.isNotEmpty() && !uiState.isFromFinishedWorkout) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "TREINO CONCLUÍDO",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.availableWorkouts.forEach { workout ->
                            val selected = workout.id == uiState.selectedWorkoutId
                            FilterChip(
                                selected = selected,
                                onClick = { onAction(CreatePostAction.SelectWorkout(workout.id)) },
                                label = { Text("${workout.modality.displayName} • +${workout.points} pts") },
                                shape = CircleShape,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }
                }
            } else if (uiState.showDebugPresets) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "SESSÃO DE TESTE (DEBUG)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Modality.entries.forEach { modality ->
                            FilterChip(
                                selected = uiState.selectedModality == modality,
                                onClick = { onAction(CreatePostAction.SelectDebugModality(modality)) },
                                label = { Text(modality.displayName) },
                                shape = CircleShape
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 30, 45).forEach { mins ->
                            FilterChip(
                                selected = uiState.durationMinutes == mins,
                                onClick = { onAction(CreatePostAction.SelectDebugDuration(mins)) },
                                label = { Text("${mins}m") },
                                shape = CircleShape
                            )
                        }
                    }
                }
            }

            // Visibility Selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "QUEM PODE VER",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PostVisibility.entries.forEach { option ->
                        FilterChip(
                            selected = uiState.visibility == option,
                            onClick = { onAction(CreatePostAction.SelectVisibility(option)) },
                            label = { Text(option.label) },
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }

            // Camera Photo Actions
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "FOTO COM A CÂMERA (OPCIONAL)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { onAction(CreatePostAction.RequestCameraPhoto) },
                        shape = CircleShape,
                        modifier = Modifier.weight(1f).height(48.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (uiState.photoBase64 == null) {
                                " Tirar foto do treino"
                            } else {
                                " Trocar foto"
                            }
                        )
                    }

                    if (uiState.photoBase64 != null) {
                        OutlinedButton(
                            onClick = { onAction(CreatePostAction.RemovePhoto) },
                            shape = CircleShape,
                            modifier = Modifier.height(48.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Remover foto",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = uiState.caption,
                onValueChange = { onAction(CreatePostAction.CaptionChanged(it)) },
                label = { Text("Legenda (opcional)") },
                placeholder = { Text("Como foi o treino hoje?") },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Live Card Preview
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "PRÉVIA DO CARD NO FEED",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                FeedPostCard(
                    post = uiState.previewPost,
                    isOnline = false,
                    onReactionClick = {},
                    showReactionBar = false
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onAction(CreatePostAction.SubmitPost) },
                    enabled = uiState.isOnline && !uiState.isSubmitting,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary
                    )
                ) {
                    Text(if (uiState.isSubmitting) "Publicando..." else "Publicar no Feed")
                }

                if (uiState.isFromFinishedWorkout) {
                    TextButton(
                        onClick = { onAction(CreatePostAction.SkipPost) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Agora não")
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CreatePostViewPreview() {
    MoviClubTheme {
        CreatePostView(
            uiState = CreatePostUiState(isFromFinishedWorkout = true),
            snackbarHostState = remember { SnackbarHostState() },
            onAction = {},
            onNavigateBack = {}
        )
    }
}
