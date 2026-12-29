package com.slabs.cardcircle.feature.lock

import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

@HiltViewModel
internal class AppLockViewModel @Inject constructor(
    @ApplicationContext context: Context
) : ViewModel() {
    private val preferences = context.getSharedPreferences("device_lock", Context.MODE_PRIVATE)
    var session by mutableStateOf(LockSession(preferences.getBoolean("enabled", false)))
        private set
    var message by mutableStateOf<String?>(null)
        private set

    fun background() { session = session.background(SystemClock.elapsedRealtime()) }
    fun foreground() { session = session.foreground(SystemClock.elapsedRealtime()) }

    fun request() {
        message = null
        session = session.request()
    }

    private var cardResult: kotlinx.coroutines.CompletableDeferred<Boolean>? = null

    fun beginCardAction(action: LockAction): kotlinx.coroutines.Deferred<Boolean>? {
        if (session.pending != null || session.locked) return null
        session = session.requestCardAction(action)
        return kotlinx.coroutines.CompletableDeferred<Boolean>().also { cardResult = it }
    }

    fun finish(success: Boolean, error: String? = null) {
        if (session.pending == null) return
        if (session.pending == LockAction.Reveal || session.pending == LockAction.Archive || session.pending == LockAction.Approve) {
            session = session.finish(success)
            cardResult?.complete(success && !session.locked)
            cardResult = null
            return
        }
        val next = session.finish(success)
        if (next.enabled != session.enabled) {
            preferences.edit().putBoolean("enabled", next.enabled).apply()
        }
        session = next
        message = error
    }
}
