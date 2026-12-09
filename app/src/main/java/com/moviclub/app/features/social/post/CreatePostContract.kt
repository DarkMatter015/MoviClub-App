package com.moviclub.app.features.social.post

import com.moviclub.app.core.domain.model.FeedPost
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.PostVisibility
import com.moviclub.app.core.domain.model.Workout

/**
 * Estado da tela de criação de postagem no Feed, mantendo [previewPost] sincronizado em tempo real
 * com o treino selecionado, legenda, visibilidade e foto capturada.
 */
data class CreatePostUiState(
    val isOnline: Boolean = true,
    val isFromFinishedWorkout: Boolean = false,
    val showDebugPresets: Boolean = false,
    val availableWorkouts: List<Workout> = emptyList(),
    val selectedWorkoutId: String = "",
    val selectedModality: Modality = Modality.RUNNING,
    val durationMinutes: Int = 25,
    val distanceKm: Double = 3.5,
    val points: Int = 220,
    val weeklyBonusAwarded: Int = 0,
    val caption: String = "",
    val visibility: PostVisibility = PostVisibility.FRIENDS,
    val photoBase64: String? = null,
    val isSubmitting: Boolean = false,
    val previewPost: FeedPost = FeedPost(
        id = "preview",
        authorUid = "",
        authorDisplayName = "Você",
        authorUsername = "",
        authorPhotoUrl = null,
        authorLeague = League.BRONZE,
        workoutId = "preview",
        modality = Modality.RUNNING,
        activeDurationSec = 1500L,
        distanceMeters = 3500.0,
        caloriesKcal = 240,
        steps = 3850,
        averagePaceSecPerKm = 428,
        points = 220,
        weeklyBonusAwarded = 0,
        effectiveStreak = 1,
        caption = "",
        photoBase64 = null,
        visibility = PostVisibility.FRIENDS,
        badges = emptyList(),
        reactionCounts = emptyMap(),
        currentUserReaction = null,
        createdAtMillis = System.currentTimeMillis()
    )
)

sealed interface CreatePostAction {
    data class SelectWorkout(val workoutId: String) : CreatePostAction
    data class SelectDebugModality(val modality: Modality) : CreatePostAction
    data class SelectDebugDuration(val minutes: Int) : CreatePostAction
    data class CaptionChanged(val caption: String) : CreatePostAction
    data class SelectVisibility(val visibility: PostVisibility) : CreatePostAction
    data object RequestCameraPhoto : CreatePostAction
    data class PhotoCapturedBase64(val base64: String?) : CreatePostAction
    data object RemovePhoto : CreatePostAction
    data object SubmitPost : CreatePostAction
    data object SkipPost : CreatePostAction
}

sealed interface CreatePostEffect {
    data object LaunchCameraCapture : CreatePostEffect
    data object PostPublished : CreatePostEffect
    data object NavigateBack : CreatePostEffect
    data class ShowMessage(val message: String) : CreatePostEffect
}
