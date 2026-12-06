package com.moviclub.app.features.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.domain.model.League
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private data class SignOutDialogState(
        val showDialog: Boolean = false,
        val pendingCountAtPrompt: Int = 0,
        val isSigningOut: Boolean = false
    )

    private val signOutState = MutableStateFlow(SignOutDialogState())

    private val _effects = Channel<ProfileEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    val uiState: StateFlow<ProfileUiState> = combine(
        authRepository.observeCurrentUserProfile(),
        authRepository.observePendingSyncCount(),
        signOutState
    ) { profile, pendingCount, dialogState ->
        ProfileUiState(
            displayName = profile?.displayName?.ifBlank { "Atleta MoviClub" } ?: "Atleta MoviClub",
            username = profile?.username.orEmpty(),
            photoUrl = profile?.photoUrl,
            profileScore = profile?.profileScore ?: 0,
            totalWorkouts = profile?.totalWorkouts ?: 0,
            bestStreak = profile?.bestStreak ?: 0,
            currentLeague = profile?.currentLeague ?: League.BRONZE,
            pendingSyncCount = pendingCount,
            showSignOutDialog = dialogState.showDialog,
            pendingSyncCountAtSignOutPrompt = dialogState.pendingCountAtPrompt,
            isSigningOut = dialogState.isSigningOut
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState()
    )

    fun onAction(action: ProfileAction) {
        when (action) {
            ProfileAction.SignOutClicked -> openSignOutConfirmation()
            ProfileAction.DismissSignOutDialog -> dismissSignOutDialog()
            ProfileAction.ConfirmSignOut -> executeSignOut()
        }
    }

    private fun openSignOutConfirmation() {
        if (signOutState.value.isSigningOut) return
        viewModelScope.launch {
            val pendingCount = authRepository.getPendingSyncCount()
            signOutState.update {
                it.copy(
                    showDialog = true,
                    pendingCountAtPrompt = pendingCount
                )
            }
        }
    }

    private fun dismissSignOutDialog() {
        if (signOutState.value.isSigningOut) return
        signOutState.update { it.copy(showDialog = false) }
    }

    private fun executeSignOut() {
        if (signOutState.value.isSigningOut) return
        viewModelScope.launch {
            signOutState.update { it.copy(isSigningOut = true) }
            authRepository.signOut()
            signOutState.update { SignOutDialogState() }
            _effects.send(ProfileEffect.NavigateToLogin)
        }
    }
}
