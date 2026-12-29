package com.slabs.cardcircle.feature.lock

internal enum class LockAction { Enable, Disable, Unlock, Reveal, Archive, Approve }

// Only the opt-in is persisted. A new process must authenticate again.
internal data class LockSession(
    val enabled: Boolean,
    val locked: Boolean = enabled,
    val pending: LockAction? = null,
    private val stoppedAt: Long? = null
) {
    fun background(now: Long) = if (enabled && stoppedAt == null) copy(stoppedAt = now) else this

    fun foreground(now: Long): LockSession {
        val start = stoppedAt ?: return this
        val expired = now < start || now - start >= 30_000L
        return copy(locked = locked || expired, stoppedAt = null)
    }

    fun request(): LockSession {
        if (pending != null) return this
        val action = when {
            locked -> LockAction.Unlock
            enabled -> LockAction.Disable
            else -> LockAction.Enable
        }
        return copy(pending = action)
    }

    fun requestReveal() = requestCardAction(LockAction.Reveal)

    fun requestCardAction(action: LockAction): LockSession {
        require(action == LockAction.Reveal || action == LockAction.Archive || action == LockAction.Approve)
        return if (locked || pending != null) this else copy(pending = action)
    }

    fun finish(success: Boolean): LockSession {
        if (!success) return copy(pending = null)
        return when (pending) {
            LockAction.Enable, LockAction.Unlock -> LockSession(enabled = true, locked = false)
            LockAction.Disable -> LockSession(enabled = false)
            LockAction.Reveal, LockAction.Archive, LockAction.Approve -> copy(pending = null)
            null -> this
        }
    }
}
