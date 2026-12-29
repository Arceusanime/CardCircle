package com.slabs.cardcircle.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import com.slabs.cardcircle.core.error.AppError
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

internal enum class LoginState {
    Ready, Choosing, Verifying, SignedIn, SigningOut, ProviderCleanupFailed, NoAccount, Offline, Failed
}

@HiltViewModel
internal class LoginViewModel @Inject constructor(private val repository: AuthRepository) : ViewModel() {
    private val current = MutableStateFlow(
        if (repository.hasSession()) LoginState.SignedIn else LoginState.Ready
    )
    val state = current.asStateFlow()
    private val unsubscribe = repository.observe { signedIn ->
        if (current.value == LoginState.SigningOut) return@observe
        if (signedIn) current.value = LoginState.SignedIn
        else current.compareAndSet(LoginState.SignedIn, LoginState.Ready)
    }

    override fun onCleared() = unsubscribe()

    fun reviewPending() = repository.reviewPending()
    fun finishReview() = repository.finishReview()

    fun requestSignOut() {
        // The dashboard leaves composition immediately. Cleanup must outlive it.
        viewModelScope.launch { signOut() }
    }

    internal suspend fun signOut() {
        if (!current.compareAndSet(LoginState.SignedIn, LoginState.SigningOut)) return
        repository.signOut()
        val cleared = withTimeoutOrNull(10_000L) { repository.clearProviderState() } == true
        current.value = when {
            repository.hasSession() -> LoginState.SignedIn
            cleared -> LoginState.Ready
            else -> LoginState.ProviderCleanupFailed
        }
    }

    suspend fun signIn(choose: suspend () -> CredentialChoice) {
        val previous = current.value
        when (previous) {
            LoginState.Choosing, LoginState.Verifying, LoginState.SignedIn, LoginState.SigningOut -> return
            else -> if (!current.compareAndSet(previous, LoginState.Choosing)) return
        }
        val choice = try {
            choose()
        } catch (cancelled: CancellationException) {
            current.compareAndSet(LoginState.Choosing, LoginState.Ready)
            throw cancelled
        }
        // A Firebase listener may have restored a session while the chooser was open.
        val next = when (choice) {
            CredentialChoice.Cancelled -> LoginState.Ready
            CredentialChoice.NoAccount -> LoginState.NoAccount
            CredentialChoice.Invalid -> LoginState.Failed
            is CredentialChoice.Selected -> LoginState.Verifying
        }
        if (!current.compareAndSet(LoginState.Choosing, next)) return
        if (choice is CredentialChoice.Selected) {
            repository.authenticate(choice.idToken) { error ->
                val result = when {
                    repository.hasSession() -> LoginState.SignedIn
                    error == AppError.NETWORK_UNAVAILABLE -> LoginState.Offline
                    else -> LoginState.Failed
                }
                current.compareAndSet(LoginState.Verifying, result)
            }
        }
    }
}
