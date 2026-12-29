package com.slabs.cardcircle.feature.lock

import android.app.Activity
import android.app.KeyguardManager
import android.os.Build
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.fragment.app.FragmentActivity
import com.slabs.cardcircle.R

internal class DevicePrompt(
    private val activity: FragmentActivity,
    private val lock: AppLockViewModel
) {
    private val legacyCredential = activity.registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { lock.finish(it.resultCode == Activity.RESULT_OK) }

    private val prompt = BiometricPrompt(activity, object : BiometricPrompt.AuthenticationCallback() {
        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            lock.finish(true)
        }

        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
            if (Build.VERSION.SDK_INT < 30 && errorCode in setOf(
                    BiometricPrompt.ERROR_NEGATIVE_BUTTON, BiometricPrompt.ERROR_LOCKOUT,
                    BiometricPrompt.ERROR_LOCKOUT_PERMANENT
                )) {
                confirmLegacyCredential()
            } else {
                val cancelled = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_CANCELED
                lock.finish(false, if (cancelled) null else errString.toString())
            }
        }
    })

    private fun title() = activity.getString(when (lock.session.pending) {
        LockAction.Archive -> R.string.archive_permanent
        LockAction.Approve -> R.string.access_approve
        LockAction.Reveal -> R.string.reveal_demo
        LockAction.Enable -> R.string.enable_lock
        LockAction.Disable -> R.string.disable_lock
        else -> R.string.unlock_title
    })

    @Suppress("DEPRECATION")
    private fun confirmLegacyCredential() {
        val intent = activity.getSystemService(KeyguardManager::class.java)
            ?.createConfirmDeviceCredentialIntent(title(), null)
        if (intent != null) legacyCredential.launch(intent)
        else lock.finish(false, activity.getString(R.string.lock_unavailable))
    }

    fun show() {
        if (lock.session.pending != null || activity.supportFragmentManager.isStateSaved) return
        lock.request()
        authenticate()
    }

    suspend fun verifyApproval() = verifyCardAction(LockAction.Approve)
    suspend fun verifyReveal() = verifyCardAction(LockAction.Reveal)
    suspend fun verifyArchive() = verifyCardAction(LockAction.Archive)

    private suspend fun verifyCardAction(action: LockAction): Boolean {
        if (activity.supportFragmentManager.isStateSaved) return false
        val result = lock.beginCardAction(action) ?: return false
        authenticate()
        return result.await()
    }

    private fun authenticate() {
        val modern = Build.VERSION.SDK_INT >= 30
        val methods = if (modern) BIOMETRIC_STRONG or DEVICE_CREDENTIAL else BIOMETRIC_STRONG
        if (BiometricManager.from(activity).canAuthenticate(methods) != BiometricManager.BIOMETRIC_SUCCESS) {
            if (!modern) confirmLegacyCredential()
            else lock.finish(false, activity.getString(R.string.lock_unavailable))
            return
        }
        val builder = BiometricPrompt.PromptInfo.Builder().setTitle(title())
            .setAllowedAuthenticators(methods)
        if (!modern) builder.setNegativeButtonText(activity.getString(R.string.use_screen_lock))
        prompt.authenticate(builder.build())
    }
}
