package com.slabs.cardcircle.feature.circles

import com.google.firebase.Timestamp
import com.slabs.cardcircle.feature.identity.CardCircleId
import org.junit.Assert.*
import org.junit.Test

class InboxTest {
    private val invite = Invitation("abcdefghijklmnopqrst", "Family", "CC-AAAAAAAA",
        CardCircleId("CC-12345678"), Timestamp(1700000000L, 123456000))

    @Test fun filtersAndBadgeExcludeResolvedInvitationsEvenAfterDeadline() {
        val pending = invite.copy(issuedAt = invite.expiresAt)
        val all = listOf(invite, pending) + listOf("accepted", "declined", "cancelled").map { invite.copy(status = it) }
        val state = InboxState(items = all, now = invite.expiresAt)
        assertEquals(1, state.count)
        assertEquals(all, state.filtered(InboxFilter.All))
        assertEquals(listOf(pending), state.filtered(InboxFilter.Pending))
        assertEquals(listOf(invite), state.filtered(InboxFilter.Expired))
    }

    @Test fun expiryIncludesExactSevenDayDeadline() {
        assertFalse(invite.expired(Timestamp(1700604800L, 123455999)))
        assertTrue(invite.expired(Timestamp(1700604800L, 123456000)))
        assertTrue(invite.expired(Timestamp(1700604801L, 0)))
    }

    @Test fun newIssueHasSamePathButDifferentVersion() {
        val next = invite.copy(issuedAt = Timestamp(1700604800L, 123456000))
        assertEquals("abcdefghijklmnopqrst_CC-12345678", next.key)
        assertEquals(invite.key, next.key)
        assertNotEquals(invite, next)
        assertFalse(next.expired(invite.expiresAt))
    }
}
