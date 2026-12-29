package com.slabs.cardcircle.feature.lock

import org.junit.Assert.*
import org.junit.Test

class LockSessionTest {
    @Test fun approvalNeedsFreshAuthenticationAndCannotUnlock() {
        val ready = LockSession(false)
        val pending = ready.requestCardAction(LockAction.Approve)
        assertEquals(LockAction.Approve, pending.pending)
        assertEquals(ready, pending.finish(false))
        assertEquals(ready, pending.finish(true))
        assertEquals(LockSession(true), LockSession(true).requestCardAction(LockAction.Approve))
    }
    @Test fun archiveRequiresSeparatePromptAndPreservesLockState() {
        for (enabled in listOf(true, false)) {
            val start = LockSession(enabled, locked = false)
            val archive = start.requestCardAction(LockAction.Archive)
            assertEquals(LockAction.Archive, archive.pending)
            assertEquals(archive, archive.requestReveal())
            assertEquals(start, archive.finish(false))
            assertEquals(start, archive.finish(true))
            assertEquals(start.requestReveal(), start.requestReveal().requestCardAction(LockAction.Archive))
        }
        val locked = LockSession(true)
        assertEquals(locked, locked.requestCardAction(LockAction.Archive))
    }
    @Test fun revealNeverChangesLockPreferencesOrUnlocksApp() {
        for (enabled in listOf(true, false)) {
            val before = LockSession(enabled, locked = false)
            val pending = before.requestReveal()
            assertEquals(LockAction.Reveal, pending.pending)
            assertEquals(before, pending.finish(false))
            assertEquals(before, pending.finish(true))
            assertEquals(before.request(), before.request().requestReveal())
        }
        assertEquals(LockSession(true), LockSession(true).requestReveal())
    }

    private val off = LockSession(false)
    private val open = off.request().finish(true)

    @Test fun cancelledUnlockRemainsLockedOnShortReturn() {
        val expired = open.background(0).foreground(30_000)
        val cancelled = expired.request().finish(false)
        assertTrue(cancelled.locked)
        assertTrue(cancelled.background(31_000).foreground(32_000).locked)
        assertEquals(open, cancelled.request().finish(true))
    }

    @Test fun cancelledDisableAfterTimeoutCannotExposeDashboard() {
        val pending = open.request().background(0).foreground(30_000)
        val cancelled = pending.finish(false)
        assertTrue(cancelled.enabled)
        assertTrue(cancelled.locked)
        assertEquals(LockAction.Unlock, cancelled.request().pending)
    }

    @Test fun disabledNeverLocks() {
        assertFalse(off.background(0).foreground(60_000).locked)
        assertEquals(off, off.request().finish(false))
    }

    @Test fun optedInColdLaunchRequiresAuthentication() {
        val cold = LockSession(true)
        assertTrue(cold.locked)
        assertEquals(LockAction.Unlock, cold.request().pending)
        assertTrue(cold.request().finish(false).locked)
        assertEquals(open, cold.request().finish(true))
    }

    @Test fun expiresAtThirtySeconds() {
        val away = open.background(100)
        assertFalse(away.foreground(30_099).locked)
        assertTrue(away.foreground(30_100).locked)
        assertTrue(away.foreground(30_101).locked)
    }

    @Test fun repeatedStopsDoNotExtendGracePeriod() {
        assertTrue(open.background(100).background(29_000).foreground(30_100).locked)
    }

    @Test fun shortReturnsResetGracePeriod() {
        val resumed = open.background(0).foreground(20_000)
        assertFalse(resumed.background(25_000).foreground(45_000).locked)
    }

    @Test fun turningOffRequiresSuccessfulAuthentication() {
        assertEquals(LockAction.Disable, open.request().pending)
        assertEquals(open, open.request().finish(false))
        assertEquals(off, open.request().finish(true))
    }

    @Test fun unsolicitedResultCannotUnlock() {
        assertTrue(LockSession(true).finish(true).locked)
        assertTrue(open.background(50).foreground(10).locked)
    }
}
