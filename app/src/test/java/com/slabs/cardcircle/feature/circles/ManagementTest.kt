package com.slabs.cardcircle.feature.circles

import com.google.firebase.Timestamp
import org.junit.Assert.*
import org.junit.Test

class ManagementTest {
    private val guest = Participant("CC-BBBBBBBB", "active", Timestamp(1700000000L,0))
    private val owner = "CC-AAAAAAAA"

    @Test fun creatorCanManageOthersButCannotExitOrRemoveSelf() {
        assertTrue(CircleChange.Archive.allowed(true, owner))
        assertTrue(CircleChange.Revoke(guest).allowed(true, owner))
        assertFalse(CircleChange.Leave.allowed(true, owner))
        assertFalse(CircleChange.Remove(guest.copy(code = owner)).allowed(true, owner))
    }

    @Test fun guestOnlyLeaves() {
        assertTrue(CircleChange.Leave.allowed(false, guest.code))
        assertFalse(CircleChange.Archive.allowed(false, guest.code))
        assertFalse(CircleChange.Remove(guest).allowed(false, guest.code))
        assertFalse(CircleChange.Revoke(guest).allowed(false, guest.code))
    }

    @Test fun revokedAccessCanBeRemovedButNotRevokedAgain() {
        val revoked = guest.copy(status = "revoked")
        assertTrue(CircleChange.Remove(revoked).allowed(true, owner))
        assertFalse(CircleChange.Revoke(revoked).allowed(true, owner))
        assertFalse(CircleChange.Remove(guest.copy(status = "left")).allowed(true, owner))
    }
}
