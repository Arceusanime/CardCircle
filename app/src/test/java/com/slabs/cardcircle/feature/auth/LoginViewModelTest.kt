package com.slabs.cardcircle.feature.auth

import com.slabs.cardcircle.core.error.AppError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class LoginViewModelTest {
    // Test-only repository. No Firebase calls or real credentials.
    private class TestRepository(var active: Boolean = false) : AuthRepository {
        var attempts = 0
        var signOuts = 0
        var cleanup: suspend () -> Boolean = { true }
        override fun signOut() {
            signOuts++
            emit(false)
        }
        override suspend fun clearProviderState() = cleanup()
        lateinit var finish: (AppError?) -> Unit
        lateinit var listener: (Boolean) -> Unit
        override fun reviewPending() = false
        override fun finishReview() = Unit
        override fun hasSession() = active
        override fun observe(onChange: (Boolean) -> Unit): () -> Unit {
            listener = onChange
            return { listener = {} }
        }
        override fun authenticate(idToken: String, complete: (AppError?) -> Unit) {
            attempts++
            finish = complete
        }
        fun emit(value: Boolean) {
            active = value
            listener(value)
        }
    }

    private val repo = TestRepository()
    private val model = LoginViewModel(repo)
    private val selected = CredentialChoice.Selected("test-only")

    @Test fun loginLogoutAndLoginAgainRequireFreshVerification() = runBlocking {
        model.signIn { selected }
        repo.emit(true)
        repo.finish(null)
        assertEquals(LoginState.SignedIn, model.state.value)
        model.signOut()
        assertEquals(LoginState.Ready, model.state.value)
        model.signIn { selected }
        assertEquals(LoginState.Verifying, model.state.value)
        repo.active = true
        repo.finish(null)
        assertEquals(LoginState.SignedIn, model.state.value)
        assertEquals(2, repo.attempts)
    }

    @Test fun sessionLossClosesRestoredDashboardAndRejectedLoginCannotReopenIt() = runBlocking {
        val activeRepo = TestRepository(true)
        val restored = LoginViewModel(activeRepo)
        activeRepo.emit(false)
        assertEquals(LoginState.Ready, restored.state.value)
        restored.signIn { selected }
        activeRepo.finish(AppError.ACCESS_DENIED)
        assertEquals(LoginState.Failed, restored.state.value)
        assertEquals(LoginState.Ready, LoginViewModel(activeRepo).state.value)
    }

    @Test fun signOutRemovesSessionBeforeProviderCleanup() = runBlocking {
        repo.emit(true)
        repo.cleanup = {
            check(!repo.hasSession())
            assertEquals(LoginState.SigningOut, model.state.value)
            model.signOut()
            model.signIn { error("Cannot sign in during cleanup") }
            true
        }
        model.signOut()
        assertEquals(1, repo.signOuts)
        assertEquals(LoginState.Ready, model.state.value)
        assertEquals(LoginState.Ready, LoginViewModel(repo).state.value)
    }

    @Test fun failedProviderCleanupLeavesDashboardClosedAndAllowsLogin() = runBlocking {
        repo.emit(true)
        repo.cleanup = { false }
        model.signOut()
        assertEquals(LoginState.ProviderCleanupFailed, model.state.value)
        model.signIn { CredentialChoice.Cancelled }
        assertEquals(LoginState.Ready, model.state.value)
    }

    @Test fun signedOutRequestsAreIgnored() = runBlocking {
        model.signOut()
        assertEquals(0, repo.signOuts)
        assertEquals(LoginState.Ready, model.state.value)
    }

    @Test fun signOutIgnoresLateVerificationResult() = runBlocking {
        model.signIn { selected }
        repo.emit(true)
        model.signOut()
        repo.finish(null)
        assertEquals(LoginState.Ready, model.state.value)
    }

    @Test fun restoredSessionDoesNotShowChooser() = runBlocking {
        val restored = LoginViewModel(TestRepository(true))
        restored.signIn { error("Unexpected chooser") }
        assertEquals(LoginState.SignedIn, restored.state.value)
    }

    @Test fun chooserFailuresNeverReachFirebase() = runBlocking {
        model.signIn { CredentialChoice.NoAccount }
        assertEquals(LoginState.NoAccount, model.state.value)
        model.signIn { CredentialChoice.Invalid }
        assertEquals(LoginState.Failed, model.state.value)
        model.signIn { CredentialChoice.Cancelled }
        assertEquals(LoginState.Ready, model.state.value)
        assertEquals(0, repo.attempts)
    }

    @Test fun screenCancellationPropagatesAndAllowsRetry() = runBlocking {
        val failure = runCatching { model.signIn { throw CancellationException() } }
        check(failure.exceptionOrNull() is CancellationException)
        assertEquals(LoginState.Ready, model.state.value)
    }

    @Test fun duplicateAttemptsAreIgnoredAndNetworkFailureCanRetry() = runBlocking {
        model.signIn {
            model.signIn { error("Duplicate chooser") }
            selected
        }
        assertEquals(LoginState.Verifying, model.state.value)
        model.signIn { error("Already verifying") }
        assertEquals(1, repo.attempts)
        repo.finish(AppError.NETWORK_UNAVAILABLE)
        assertEquals(LoginState.Offline, model.state.value)
        model.signIn { selected }
        repo.active = true
        repo.finish(null)
        assertEquals(LoginState.SignedIn, model.state.value)
    }

    @Test fun successCallbackAloneDoesNotUnlockDashboard() = runBlocking {
        model.signIn { selected }
        repo.finish(null)
        assertEquals(LoginState.Failed, model.state.value)
    }

    @Test fun lateChooserResultCannotOverrideRestoredSession() = runBlocking {
        model.signIn {
            repo.emit(true)
            CredentialChoice.Cancelled
        }
        assertEquals(LoginState.SignedIn, model.state.value)
        repo.emit(false)
        assertEquals(LoginState.Ready, model.state.value)
    }

    @Test fun lateFailureCannotOverrideSessionUpdate() = runBlocking {
        model.signIn { selected }
        repo.emit(true)
        repo.finish(AppError.ACCESS_DENIED)
        assertEquals(LoginState.SignedIn, model.state.value)
    }
}
