package com.slabs.cardcircle.feature.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.ClearCredentialException
import dagger.hilt.android.qualifiers.ApplicationContext

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.slabs.cardcircle.core.error.AppError
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object AuthModule {
    @Provides @Singleton
    fun firebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

    @Provides @Singleton
    fun repository(auth: FirebaseAuth, @ApplicationContext context: Context): AuthRepository =
        FirebaseAuthRepository(auth, CredentialManager.create(context),
            context.getSharedPreferences("profile_review", Context.MODE_PRIVATE))
}

internal fun hasGoogleSession(anonymous: Boolean, providers: List<String>) =
    !anonymous && GoogleAuthProvider.PROVIDER_ID in providers

internal fun authError(cause: Exception?): AppError = when (cause) {
    is FirebaseNetworkException -> AppError.NETWORK_UNAVAILABLE
    is FirebaseAuthException -> AppError.ACCESS_DENIED
    else -> AppError.UNEXPECTED
}

internal class FirebaseAuthRepository(
    private val auth: FirebaseAuth,
    private val credentials: CredentialManager,
    private val reviews: android.content.SharedPreferences
) : AuthRepository {
    private var verifying = false

    override fun reviewPending() = auth.currentUser?.let { reviews.getBoolean(it.uid, false) } == true

    override fun finishReview() {
        auth.currentUser?.let { reviews.edit().remove(it.uid).apply() }
    }

    override fun signOut() = auth.signOut()

    override suspend fun clearProviderState(): Boolean = try {
        credentials.clearCredentialState(ClearCredentialStateRequest())
        true
    } catch (_: ClearCredentialException) {
        false
    }

    override fun hasSession() = auth.currentUser?.let { user ->
        hasGoogleSession(user.isAnonymous, user.providerData.map { it.providerId })
    } == true

    override fun observe(onChange: (Boolean) -> Unit): () -> Unit {
        val listener = FirebaseAuth.AuthStateListener {
            // The auth listener can fire before the sign-in result contains isNewUser.
            if (!verifying) onChange(hasSession())
        }
        auth.addAuthStateListener(listener)
        return { auth.removeAuthStateListener(listener) }
    }

    override fun authenticate(idToken: String, complete: (AppError?) -> Unit) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        verifying = true
        auth.signInWithCredential(credential).addOnCompleteListener { task ->
                if (task.isSuccessful && task.result.additionalUserInfo?.isNewUser == true) {
                    task.result.user?.let { reviews.edit().putBoolean(it.uid, true).apply() }
                }
                verifying = false
                complete(if (task.isSuccessful) null else authError(task.exception))
            }
    }
}
