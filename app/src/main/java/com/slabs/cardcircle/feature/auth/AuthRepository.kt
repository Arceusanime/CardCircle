package com.slabs.cardcircle.feature.auth

import com.slabs.cardcircle.core.error.AppError

internal interface AuthRepository {
    fun reviewPending(): Boolean
    fun finishReview()
    fun signOut()
    suspend fun clearProviderState(): Boolean
    fun hasSession(): Boolean
    fun observe(onChange: (Boolean) -> Unit): () -> Unit
    fun authenticate(idToken: String, complete: (AppError?) -> Unit)
}

internal sealed interface CredentialChoice {
    class Selected(val idToken: String) : CredentialChoice
    data object Cancelled : CredentialChoice
    data object NoAccount : CredentialChoice
    data object Invalid : CredentialChoice
}
