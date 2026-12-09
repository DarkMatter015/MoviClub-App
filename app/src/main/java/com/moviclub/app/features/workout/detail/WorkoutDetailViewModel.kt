package com.moviclub.app.features.workout.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.repository.WorkoutRepository
import com.moviclub.app.core.util.PolylineCodec
import com.moviclub.app.features.workout.summary.WorkoutSummaryUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel da tela de detalhe de um treino do histórico.
 *
 * Observa o treino em tempo real (refletindo mudanças de `syncStatus`), decodifica a polilinha
 * do percurso GPS e impõe a regra de imutabilidade: edição de descrição e exclusão só são
 * permitidas enquanto o registro ainda não foi sincronizado com a nuvem (`canEditOrDelete`).
 */
@HiltViewModel
class WorkoutDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val workoutRepository: WorkoutRepository
) : ViewModel() {

    private val workoutId: String = savedStateHandle.get<String>("workoutId").orEmpty()

    private data class LocalDetailState(
        val showEditDescriptionDialog: Boolean = false,
        val editDescriptionDraft: String = "",
        val showDeleteDialog: Boolean = false,
        val isProcessing: Boolean = false
    )

    private val localState = MutableStateFlow(LocalDetailState())
    private val _effects = Channel<WorkoutDetailEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private val workoutFlow = if (workoutId.isBlank()) {
        flowOf(null)
    } else {
        workoutRepository.observeWorkoutById(workoutId)
    }

    val uiState: StateFlow<WorkoutDetailUiState> = combine(
        workoutFlow,
        localState
    ) { workout, local ->
        val points = workout?.routePolyline
            ?.takeIf { it.isNotBlank() }
            ?.let { PolylineCodec.decode(it) }
            ?: emptyList()

        WorkoutDetailUiState(
            isLoading = false,
            workout = workout,
            routePoints = points,
            showEditDescriptionDialog = local.showEditDescriptionDialog,
            editDescriptionDraft = local.editDescriptionDraft,
            showDeleteDialog = local.showDeleteDialog,
            isProcessing = local.isProcessing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WorkoutDetailUiState(isLoading = true)
    )

    fun onAction(action: WorkoutDetailAction) {
        when (action) {
            WorkoutDetailAction.OpenEditDescriptionDialog -> {
                val workout = uiState.value.workout ?: return
                // Imutabilidade pós-sync: impede alteração local após confirmação na nuvem.
                if (!workout.canEditOrDelete) return
                localState.update {
                    it.copy(
                        showEditDescriptionDialog = true,
                        editDescriptionDraft = workout.description.orEmpty()
                    )
                }
            }

            is WorkoutDetailAction.UpdateDescriptionDraft -> {
                localState.update {
                    it.copy(
                        editDescriptionDraft = action.text.take(WorkoutSummaryUiState.MAX_DESCRIPTION_LENGTH)
                    )
                }
            }

            WorkoutDetailAction.DismissEditDescriptionDialog -> {
                localState.update { it.copy(showEditDescriptionDialog = false) }
            }

            WorkoutDetailAction.ConfirmEditDescription -> confirmEditDescription()

            WorkoutDetailAction.OpenDeleteDialog -> {
                val workout = uiState.value.workout ?: return
                // Exclusão permitida somente para registros locais pendentes ou com falha de envio.
                if (!workout.canEditOrDelete) return
                localState.update { it.copy(showDeleteDialog = true) }
            }

            WorkoutDetailAction.DismissDeleteDialog -> {
                localState.update { it.copy(showDeleteDialog = false) }
            }

            WorkoutDetailAction.ConfirmDeleteWorkout -> confirmDeleteWorkout()

            WorkoutDetailAction.RetrySync -> {
                workoutRepository.enqueueSync()
                viewModelScope.launch {
                    _effects.send(WorkoutDetailEffect.ShowMessage("Sincronização enfileirada."))
                }
            }
        }
    }

    private fun confirmEditDescription() {
        if (localState.value.isProcessing || workoutId.isBlank()) return
        val newDescription = localState.value.editDescriptionDraft.trim()
        localState.update { it.copy(isProcessing = true) }

        viewModelScope.launch {
            val result = workoutRepository.updateUnsyncedDescription(workoutId, newDescription)
            localState.update {
                it.copy(
                    isProcessing = false,
                    showEditDescriptionDialog = false
                )
            }
            result.fold(
                onSuccess = {
                    _effects.send(WorkoutDetailEffect.ShowMessage("Descrição atualizada."))
                },
                onFailure = { error ->
                    _effects.send(
                        WorkoutDetailEffect.ShowMessage(
                            error.message ?: "Não foi possível atualizar a descrição."
                        )
                    )
                }
            )
        }
    }

    private fun confirmDeleteWorkout() {
        if (localState.value.isProcessing || workoutId.isBlank()) return
        localState.update { it.copy(isProcessing = true, showDeleteDialog = false) }

        viewModelScope.launch {
            val result = workoutRepository.deleteUnsyncedWorkout(workoutId)
            localState.update { it.copy(isProcessing = false) }
            result.fold(
                onSuccess = {
                    _effects.send(WorkoutDetailEffect.WorkoutDeleted)
                },
                onFailure = { error ->
                    _effects.send(
                        WorkoutDetailEffect.ShowMessage(
                            error.message ?: "Não foi possível excluir o treino."
                        )
                    )
                }
            )
        }
    }
}
