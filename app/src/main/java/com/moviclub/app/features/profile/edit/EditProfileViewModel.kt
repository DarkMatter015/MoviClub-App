package com.moviclub.app.features.profile.edit

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.moviclub.app.core.data.local.dao.UserDao
import com.moviclub.app.core.data.local.prefs.UserPreferencesDataStore
import com.moviclub.app.core.data.remote.dto.UsernameLookupDto
import com.moviclub.app.core.data.repository.AuthRepository
import com.moviclub.app.core.sync.NetworkMonitor
import com.moviclub.app.core.util.DispatcherProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private val UsernameRegex = Regex("^[a-z0-9_]{3,20}$")

@Immutable
data class EditProfileUiState(
    val displayName: String = "",
    val username: String = "",
    val photoUrl: String? = null,
    val displayNameError: String? = null,
    val usernameError: String? = null,
    val saveError: String? = null,
    val isSaving: Boolean = false
) {
    val canSave: Boolean
        get() = !isSaving &&
            displayName.trim().length >= 2 &&
            UsernameRegex.matches(username) &&
            displayNameError == null &&
            usernameError == null
}

sealed interface EditProfileAction {
    data class DisplayNameChanged(val value: String) : EditProfileAction
    data class UsernameChanged(val value: String) : EditProfileAction
    data object Save : EditProfileAction
    data object Back : EditProfileAction
}

sealed interface EditProfileEffect {
    data object Saved : EditProfileEffect
    data object NavigateBack : EditProfileEffect
}

@HiltViewModel
class EditProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val userDao: UserDao,
    private val preferencesDataStore: UserPreferencesDataStore,
    private val firestore: FirebaseFirestore,
    private val networkMonitor: NetworkMonitor,
    private val dispatchers: DispatcherProvider
) : ViewModel() {

    private var originalUsername: String = ""

    private val _uiState = MutableStateFlow(EditProfileUiState())
    val uiState: StateFlow<EditProfileUiState> = _uiState.asStateFlow()

    private val effects = Channel<EditProfileEffect>(Channel.BUFFERED)
    val effect: Flow<EditProfileEffect> = effects.receiveAsFlow()

    init {
        viewModelScope.launch {
            val profile = authRepository.observeCurrentUserProfile().firstOrNull()
            if (profile != null) {
                originalUsername = profile.username
                _uiState.update {
                    it.copy(
                        displayName = profile.displayName,
                        username = profile.username,
                        photoUrl = profile.photoUrl
                    )
                }
            }
        }
    }

    fun onAction(action: EditProfileAction) {
        when (action) {
            is EditProfileAction.DisplayNameChanged -> {
                val trimmed = action.value.take(40)
                val error = if (trimmed.trim().length < 2) {
                    "Informe pelo menos 2 caracteres."
                } else {
                    null
                }
                _uiState.update {
                    it.copy(displayName = trimmed, displayNameError = error, saveError = null)
                }
            }

            is EditProfileAction.UsernameChanged -> {
                val normalized = action.value.lowercase().trim().take(20)
                val error = when {
                    normalized.length < 3 -> "Mínimo de 3 caracteres."
                    !UsernameRegex.matches(normalized) -> "Use apenas letras minúsculas, números e _."
                    else -> null
                }
                _uiState.update {
                    it.copy(username = normalized, usernameError = error, saveError = null)
                }
            }

            EditProfileAction.Save -> saveChanges()
            EditProfileAction.Back -> sendEffect(EditProfileEffect.NavigateBack)
        }
    }

    private fun saveChanges() {
        val state = _uiState.value
        if (!state.canSave) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, saveError = null) }
            try {
                val newName = state.displayName.trim()
                val newUsername = state.username
                val usernameChanged = newUsername != originalUsername

                if (usernameChanged) {
                    if (!networkMonitor.isCurrentlyOnline()) {
                        _uiState.update {
                            it.copy(
                                isSaving = false,
                                usernameError = "Conecte-se à internet para alterar seu @username."
                            )
                        }
                        return@launch
                    }
                    val availability = authRepository.checkUsernameAvailability(newUsername)
                    val isAvailable = availability.getOrElse { error ->
                        _uiState.update {
                            it.copy(
                                isSaving = false,
                                saveError = error.message ?: "Não foi possível validar o @username."
                            )
                        }
                        return@launch
                    }
                    if (!isAvailable) {
                        _uiState.update {
                            it.copy(
                                isSaving = false,
                                usernameError = "Este @username já está em uso. Escolha outro."
                            )
                        }
                        return@launch
                    }
                }

                withContext(dispatchers.io) {
                    val uid = preferencesDataStore.getActiveUid()
                        ?: authRepository.currentUserUid
                        ?: error("Usuário não autenticado.")

                    if (networkMonitor.isCurrentlyOnline()) {
                        val userRef = firestore.collection("users").document(uid)
                        if (usernameChanged) {
                            val newUsernameRef = firestore.collection("usernames").document(newUsername)
                            val oldUsernameRef = originalUsername.takeIf { it.isNotBlank() }?.let {
                                firestore.collection("usernames").document(it)
                            }
                            firestore.runTransaction { tx ->
                                val existingNew = tx.get(newUsernameRef)
                                if (existingNew.exists() && existingNew.getString("uid") != uid) {
                                    throw IllegalStateException("Este @username já está em uso.")
                                }
                                tx.set(newUsernameRef, UsernameLookupDto(uid = uid, createdAt = Timestamp.now()))
                                oldUsernameRef?.let { tx.delete(it) }
                                tx.set(
                                    userRef,
                                    mapOf(
                                        "displayName" to newName,
                                        "username" to newUsername,
                                        "updatedAt" to Timestamp.now()
                                    ),
                                    SetOptions.merge()
                                )
                            }.await()
                        } else {
                            userRef.set(
                                mapOf(
                                    "displayName" to newName,
                                    "updatedAt" to Timestamp.now()
                                ),
                                SetOptions.merge()
                            ).await()
                        }
                    }

                    val existingLocal = userDao.getProfile(uid)
                    if (existingLocal != null) {
                        userDao.upsertProfile(
                            existingLocal.copy(
                                displayName = newName,
                                username = newUsername,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                }

                originalUsername = newUsername
                _uiState.update { it.copy(isSaving = false) }
                sendEffect(EditProfileEffect.Saved)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        saveError = e.message ?: "Não foi possível salvar as alterações."
                    )
                }
            }
        }
    }

    private fun sendEffect(effect: EditProfileEffect) {
        viewModelScope.launch { effects.send(effect) }
    }
}
