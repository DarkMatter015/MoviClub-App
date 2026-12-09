package com.moviclub.app.features.social.post

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.BuildConfig
import com.moviclub.app.core.data.local.dao.WorkoutDao
import com.moviclub.app.core.data.mapper.toDomain
import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.data.repository.FeedRepository
import com.moviclub.app.core.domain.calculator.CaloriesCalculator
import com.moviclub.app.core.domain.calculator.PointsCalculator
import com.moviclub.app.core.domain.calculator.SocialGamificationCalculator
import com.moviclub.app.core.domain.model.FeedPost
import com.moviclub.app.core.domain.model.League
import com.moviclub.app.core.domain.model.Modality
import com.moviclub.app.core.domain.model.PostVisibility
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.util.DateTimeKeys
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel da criação de postagem no Feed.
 *
 * Suporta dois fluxos de entrada via `SavedStateHandle`: pós-treino recém-finalizado
 * (`finishedModality` / `finishedDurationSec`) ou seleção manual dentre os últimos 15 treinos
 * concluídos no Room (com presets de debug em builds `BuildConfig.DEBUG` quando não há treinos).
 * Recalcula métricas/badges em tempo real para alimentar a prévia ao vivo do card.
 */
@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class CreatePostViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val authRepository: AuthRepository,
    private val feedRepository: FeedRepository,
    private val workoutDao: WorkoutDao,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val argWorkoutId: String? = savedStateHandle.get<String>("workoutId")
    private val argModality: Modality? = savedStateHandle.get<String>("finishedModality")
        ?.let { raw -> Modality.entries.firstOrNull { it.name == raw } }
    private val argDurationSec: Long? = savedStateHandle.get<Long>("finishedDurationSec")

    private data class FormState(
        val selectedWorkoutId: String = "",
        val debugModality: Modality = Modality.RUNNING,
        val debugMinutes: Int = 25,
        val caption: String = "",
        val visibility: PostVisibility = PostVisibility.FRIENDS,
        val photoBase64: String? = null,
        val isSubmitting: Boolean = false
    )

    private val formState = MutableStateFlow(
        FormState(
            selectedWorkoutId = argWorkoutId.orEmpty(),
            debugModality = argModality ?: Modality.RUNNING,
            debugMinutes = ((argDurationSec ?: 1500L) / 60L).toInt().coerceAtLeast(1)
        )
    )

    private val _effects = Channel<CreatePostEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private val workoutsFlow = authRepository.observeCurrentUserProfile()
        .flatMapLatest { profile ->
            if (profile == null) {
                flowOf(emptyList())
            } else {
                workoutDao.observeCompletedWorkouts(profile.uid)
                    .map { list -> list.take(15).map { it.toDomain() } }
            }
        }

    val uiState: StateFlow<CreatePostUiState> = combine(
        networkMonitor.isOnline,
        authRepository.observeCurrentUserProfile(),
        workoutsFlow,
        formState
    ) { isOnline, profile, workouts, form ->
        // Quando vem de um treino recém-finalizado, prioriza os argumentos da sessão sobre o histórico do Room.
        val isFinishedSession = argModality != null && argDurationSec != null
        val selectedWorkout = workouts.firstOrNull { it.id == form.selectedWorkoutId }
            ?: if (!isFinishedSession) workouts.firstOrNull() else null

        val activeModality = selectedWorkout?.modality ?: form.debugModality
        val activeDurationSec = when {
            selectedWorkout != null -> selectedWorkout.activeDurationSec.coerceAtLeast(60L)
            isFinishedSession -> (argDurationSec ?: 60L).coerceAtLeast(60L)
            else -> (form.debugMinutes * 60L).coerceAtLeast(60L)
        }
        val distanceMeters = when {
            selectedWorkout != null -> selectedWorkout.distanceMeters
            !activeModality.usesLocation -> 0.0
            activeModality == Modality.RUNNING -> (activeDurationSec / 60.0) * 160.0
            else -> (activeDurationSec / 60.0) * 85.0
        }
        val completedSetsCount = when {
            selectedWorkout != null -> selectedWorkout.completedSetsCount
            activeModality == Modality.GYM -> ((activeDurationSec / 60L) / 3L).toInt().coerceAtLeast(6)
            else -> 0
        }
        val totalVolumeKg = when {
            selectedWorkout != null -> selectedWorkout.totalVolumeKg
            activeModality == Modality.GYM -> (activeDurationSec / 60.0) * 85.0
            else -> 0.0
        }
        val exercisesCount = when {
            selectedWorkout != null -> selectedWorkout.gymExercises.size
            activeModality == Modality.GYM -> 5
            else -> 0
        }
        val routineName = when {
            selectedWorkout != null && activeModality == Modality.GYM ->
                selectedWorkout.description?.takeIf { it.isNotBlank() }
            selectedWorkout == null && activeModality == Modality.GYM -> "Treino de Força"
            else -> null
        }
        val steps = when {
            selectedWorkout != null -> selectedWorkout.steps
            activeModality == Modality.WALKING -> ((activeDurationSec / 60L) * 105L).toInt()
            activeModality == Modality.RUNNING -> ((activeDurationSec / 60L) * 155L).toInt()
            else -> 0
        }
        val averagePaceSecPerKm = if (activeModality.usesLocation && distanceMeters >= 50.0 && activeDurationSec > 0L) {
            (activeDurationSec / (distanceMeters / 1000.0)).toInt().coerceIn(60, 3600)
        } else {
            null
        }
        val caloriesKcal = selectedWorkout?.caloriesKcal?.takeIf { it > 0 }
            ?: CaloriesCalculator.estimate(
                modality = activeModality,
                activeDurationSec = activeDurationSec,
                distanceMeters = distanceMeters,
                completedGymSets = completedSetsCount,
                totalGymVolumeKg = totalVolumeKg
            )
        val points = selectedWorkout?.points ?: PointsCalculator.calculate(
            modality = activeModality,
            activeMinutes = activeDurationSec / 60.0,
            distanceKilometers = distanceMeters / 1000.0,
            averageIntensity = 2.0,
            completedGymSets = completedSetsCount,
            totalGymVolumeKg = totalVolumeKg
        )
        val weeklyBonus = selectedWorkout?.weeklyBonusAwarded ?: 0
        val streak = DateTimeKeys.effectiveStreak(
            currentStreak = profile?.currentStreak ?: 0,
            lastWorkoutDate = profile?.lastWorkoutDate
        ).coerceAtLeast(1)

        val badges = SocialGamificationCalculator.computePostBadges(
            modality = activeModality,
            activeDurationSec = activeDurationSec,
            distanceMeters = distanceMeters,
            points = points,
            weeklyBonusAwarded = weeklyBonus,
            effectiveStreak = streak
        )

        val previewPost = FeedPost(
            id = "preview_post",
            authorUid = profile?.uid.orEmpty(),
            authorDisplayName = profile?.displayName?.ifBlank { "Atleta MoviClub" } ?: "Atleta MoviClub",
            authorUsername = profile?.username.orEmpty(),
            authorPhotoUrl = profile?.photoUrl,
            authorLeague = profile?.currentLeague ?: League.BRONZE,
            workoutId = selectedWorkout?.id ?: "session_preview",
            modality = activeModality,
            activeDurationSec = activeDurationSec,
            distanceMeters = distanceMeters,
            caloriesKcal = caloriesKcal,
            steps = steps,
            averagePaceSecPerKm = averagePaceSecPerKm,
            totalVolumeKg = totalVolumeKg,
            completedSetsCount = completedSetsCount,
            exercisesCount = exercisesCount,
            routineName = routineName,
            points = points,
            weeklyBonusAwarded = weeklyBonus,
            effectiveStreak = streak,
            caption = form.caption,
            photoBase64 = form.photoBase64,
            visibility = form.visibility,
            badges = badges,
            reactionCounts = emptyMap(),
            currentUserReaction = null,
            createdAtMillis = System.currentTimeMillis()
        )

        CreatePostUiState(
            isOnline = isOnline,
            isFromFinishedWorkout = isFinishedSession,
            showDebugPresets = !isFinishedSession && selectedWorkout == null && BuildConfig.DEBUG,
            availableWorkouts = workouts,
            selectedWorkoutId = selectedWorkout?.id.orEmpty(),
            selectedModality = activeModality,
            durationMinutes = (activeDurationSec / 60L).toInt().coerceAtLeast(1),
            distanceKm = distanceMeters / 1000.0,
            points = points,
            weeklyBonusAwarded = weeklyBonus,
            caption = form.caption,
            visibility = form.visibility,
            photoBase64 = form.photoBase64,
            isSubmitting = form.isSubmitting,
            previewPost = previewPost
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CreatePostUiState()
    )

    fun onAction(action: CreatePostAction) {
        when (action) {
            is CreatePostAction.SelectWorkout -> formState.update { it.copy(selectedWorkoutId = action.workoutId) }
            is CreatePostAction.SelectDebugModality -> formState.update { it.copy(debugModality = action.modality) }
            is CreatePostAction.SelectDebugDuration -> formState.update { it.copy(debugMinutes = action.minutes) }
            is CreatePostAction.CaptionChanged -> formState.update { it.copy(caption = action.caption.take(280)) }
            is CreatePostAction.SelectVisibility -> formState.update { it.copy(visibility = action.visibility) }
            CreatePostAction.RequestCameraPhoto -> {
                viewModelScope.launch { _effects.send(CreatePostEffect.LaunchCameraCapture) }
            }
            is CreatePostAction.PhotoCapturedBase64 -> {
                if (action.base64.isNullOrBlank()) {
                    sendMessage("Não foi possível processar a foto capturada.")
                } else {
                    formState.update { it.copy(photoBase64 = action.base64) }
                }
            }
            CreatePostAction.RemovePhoto -> formState.update { it.copy(photoBase64 = null) }
            CreatePostAction.SubmitPost -> submitPost()
            CreatePostAction.SkipPost -> {
                viewModelScope.launch { _effects.send(CreatePostEffect.NavigateBack) }
            }
        }
    }

    /** Publica o post usando as métricas consolidadas da prévia (inclusive foto Base64 opcional). */
    private fun submitPost() {
        if (formState.value.isSubmitting) return
        if (!networkMonitor.isCurrentlyOnline()) {
            sendMessage("Conecte-se à internet para publicar no feed.")
            return
        }

        val current = uiState.value
        val workoutId = current.selectedWorkoutId.ifBlank { UUID.randomUUID().toString() }

        viewModelScope.launch {
            formState.update { it.copy(isSubmitting = true) }
            val preview = current.previewPost
            val result = feedRepository.createPost(
                workoutId = workoutId,
                modality = current.selectedModality,
                activeDurationSec = preview.activeDurationSec,
                distanceMeters = preview.distanceMeters,
                points = current.points,
                weeklyBonusAwarded = current.weeklyBonusAwarded,
                caption = current.caption,
                photoBase64 = current.photoBase64,
                visibility = current.visibility,
                caloriesKcal = preview.caloriesKcal,
                steps = preview.steps,
                averagePaceSecPerKm = preview.averagePaceSecPerKm,
                totalVolumeKg = preview.totalVolumeKg,
                completedSetsCount = preview.completedSetsCount,
                exercisesCount = preview.exercisesCount,
                routineName = preview.routineName
            )
            formState.update { it.copy(isSubmitting = false) }
            result.onSuccess {
                _effects.send(CreatePostEffect.PostPublished)
            }.onFailure { error ->
                sendMessage(error.message ?: "Erro ao publicar postagem.")
            }
        }
    }

    private fun sendMessage(message: String) {
        viewModelScope.launch { _effects.send(CreatePostEffect.ShowMessage(message)) }
    }
}
