package com.slabs.cardcircle.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import com.slabs.cardcircle.core.error.AppError
import com.slabs.cardcircle.core.ui.UiState
import com.slabs.cardcircle.feature.identity.IdentityRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

internal data class ProfileState(
    val account: UiState<Profile> = UiState.Loading,
    val saving: Boolean = false,
    val saveFailed: Boolean = false
)

@HiltViewModel
internal class ProfileViewModel @Inject constructor(
    identity: IdentityRepository,
    private val repository: ProfileRepository
) : ViewModel() {
    private val current = MutableStateFlow(ProfileState())
    val state = current.asStateFlow()
    private var uid: String? = null
    private var operation: Job? = null

    init {
        viewModelScope.launch {
            identity.accounts.collect {
                operation?.cancel()
                uid = it
                current.value = ProfileState()
                if (it != null) reload()
            }
        }
    }

    suspend fun sync(code: String): Boolean {
        val owner = uid ?: return false
        return try {
            repository.sync(owner, code)
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) { false }
    }

    fun observeName(circle: String, target: String) =
        uid?.let { repository.observeName(it, circle, target) } ?: kotlinx.coroutines.flow.flowOf<String?>(null)

    fun reload() {
        val owner = uid ?: return
        if (current.value.saving) return
        operation?.cancel()
        current.value = ProfileState()
        operation = viewModelScope.launch {
            try {
                current.value = ProfileState(UiState.Content(repository.read(owner)))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                val reason = when ((error as? FirebaseFirestoreException)?.code) {
                    FirebaseFirestoreException.Code.PERMISSION_DENIED -> AppError.ACCESS_DENIED
                    FirebaseFirestoreException.Code.UNAVAILABLE -> AppError.NETWORK_UNAVAILABLE
                    else -> AppError.UNEXPECTED
                }
                current.value = ProfileState(UiState.Failure(reason))
            }
        }
    }

    fun save(input: String) {
        val owner = uid ?: return
        val state = current.value
        val profile = (state.account as? UiState.Content)?.value ?: return
        val name = input.trim()
        if (state.saving || !validDisplayName(name) || profile.displayName == name) return
        current.value = state.copy(saving = true, saveFailed = false)
        operation = viewModelScope.launch {
            try {
                repository.save(owner, name)
                current.value = ProfileState(UiState.Content(profile.copy(displayName = name)))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                current.value = state.copy(saveFailed = true)
            }
        }
    }
}
