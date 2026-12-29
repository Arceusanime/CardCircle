package com.slabs.cardcircle.feature.auth

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.slabs.cardcircle.R

internal suspend fun chooseGoogleCredential(activity: Activity): CredentialChoice = try {
    val option = GetSignInWithGoogleOption.Builder(
        activity.getString(R.string.default_web_client_id)
    ).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
    val credential = CredentialManager.create(activity).getCredential(activity, request).credential
    if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
        if (token.isBlank()) CredentialChoice.Invalid else CredentialChoice.Selected(token)
    } else CredentialChoice.Invalid
} catch (_: GetCredentialCancellationException) {
    CredentialChoice.Cancelled
} catch (_: NoCredentialException) {
    CredentialChoice.NoAccount
} catch (_: GetCredentialException) {
    CredentialChoice.Invalid
} catch (_: GoogleIdTokenParsingException) {
    CredentialChoice.Invalid
}
