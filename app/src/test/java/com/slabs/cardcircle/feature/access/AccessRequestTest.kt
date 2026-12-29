package com.slabs.cardcircle.feature.access

import com.slabs.cardcircle.feature.access.domain.AccessPolicy
import org.junit.Assert.*
import org.junit.Test

class AccessRequestTest {
    private val start = AccessPolicy.indiaMidnight(21_000)
    private val item = AccessRequest("id", "card", "circle", "owner", "member", 100, "Trip",
        21_001, start, "pending", null)

    @Test fun exactAvailableAmountAndDateBoundaries() {
        val terms = RequestTerms(100, "Trip", 21_001)
        assertTrue(terms.valid(100, start))
        assertFalse(terms.valid(99, start))
        assertFalse(terms.valid(100, start + 86_400_000L))
        assertFalse(terms.copy(reason = " ").valid(100, start))
        assertFalse(terms.copy(paise = 10_000_001).valid(Long.MAX_VALUE, start))
    }

    @Test fun expiryDoesNotRelabelClosedDecisions() {
        assertEquals("pending", item.stateAt(start + 86_399_999L))
        assertEquals("expired", item.stateAt(start + 86_400_000L))
        for (state in listOf("revoked", "rejected", "cancelled"))
            assertEquals(state, item.copy(status = state).stateAt(start + 172_800_000L))
    }

    @Test fun authorizationDependsOnRoleAndTime() {
        assertTrue(AccessDecision.Approve.allowed(item, "owner", start))
        assertFalse(AccessDecision.Approve.allowed(item, "member", start))
        assertFalse(AccessDecision.Approve.allowed(item, "owner", start + 86400000))
        assertTrue(AccessDecision.Cancel.allowed(item, "member", start))
        assertFalse(AccessDecision.Reject.allowed(item, "member", start))
        assertTrue(AccessDecision.Revoke.allowed(item.copy(status = "approved", decision = start), "owner", start))
    }

    @Test fun approvalAndRevocationChangeOnlyTheExactAmount() {
        assertEquals(100L, AccessDecision.Approve.newReservation(25, 100, 75))
        assertEquals(25L, AccessDecision.Revoke.newReservation(100, 100, 75))
        assertTrue(runCatching { AccessDecision.Approve.newReservation(50, 100, 51) }.isFailure)
        assertTrue(runCatching { AccessDecision.Revoke.newReservation(10, 100, 11) }.isFailure)
    }

    @Test fun revealRequiresCurrentMemberAndUnexpiredApproval() {
        val approved = item.copy(status = "approved", decision = start)
        assertTrue(approved.canReveal("member", start))
        assertFalse(approved.canReveal("other", start))
        assertFalse(approved.canReveal("member", start + 86400000L))
        assertFalse(approved.copy(status = "revoked").canReveal("member", start))
        assertFalse(item.canReveal("member", start))
    }

    @Test fun approvalGetsItsOwnDay() {
        val approved = item.copy(status = "approved", decision = start + 5000L)
        assertEquals("approved", approved.stateAt(start + 86_400_000L))
        assertEquals("expired", approved.stateAt(start + 86_405_000L))
    }
}
