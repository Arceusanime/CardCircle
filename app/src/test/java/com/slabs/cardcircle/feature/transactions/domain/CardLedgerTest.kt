package com.slabs.cardcircle.feature.transactions.domain

import com.slabs.cardcircle.feature.access.domain.AccessPolicy
import org.junit.Assert.*
import org.junit.Test

class CardLedgerTest {
    private val card = CardLedger(5_000_000, 1_000_000, 0, GrantLedger(1_000_000, 0, 0, false))

    @Test fun spendingThenExpiryOnlyReleasesUnusedFunds() {
        val used = card.approvePayment(200_000).approvePayment(400_000)
        assertEquals(4_000_000L, used.available)
        val expired = used.endAccess()
        assertEquals(4_400_000L, expired.available)
        assertEquals(600_000L, expired.outstanding)
        assertEquals(0L, expired.reserved)
        val partial = expired.confirmRepayment(100_000)
        assertEquals(4_500_000L, partial.available)
        assertEquals(card.limit, partial.confirmRepayment(500_000).available)
    }

    @Test fun repaymentCannotRecycleGrantOrOverpay() {
        val settled = card.approvePayment(999_999).confirmRepayment(999_999)
        assertEquals(1L, settled.grant.reserved)
        assertThrows(IllegalArgumentException::class.java) { settled.approvePayment(2) }
        assertThrows(IllegalArgumentException::class.java) { settled.confirmRepayment(1) }
        assertEquals(0L, settled.approvePayment(1).grant.reserved)
    }

    @Test fun closingOneGrantPreservesOtherReservationsAndDebts() {
        val shared = card.copy(reserved = 1_200_000, outstanding = 300_000)
        val ended = shared.approvePayment(1).endAccess()
        assertEquals(200_000L, ended.reserved)
        assertEquals(300_001L, ended.outstanding)
        assertThrows(IllegalArgumentException::class.java) { ended.confirmRepayment(2) }
        assertThrows(IllegalArgumentException::class.java) { ended.endAccess() }
        assertThrows(IllegalArgumentException::class.java) { ended.approvePayment(1) }
    }

    @Test fun protectsCreditFloorAndRejectsInvalidAmountsWithoutOverflow() {
        val high = card.copy(limit = Long.MAX_VALUE, outstanding = Long.MAX_VALUE - card.reserved)
        assertEquals(0L, high.approvePayment(card.reserved).available)
        assertThrows(IllegalArgumentException::class.java) { high.copy(limit = Long.MAX_VALUE - 1) }
        assertThrows(IllegalArgumentException::class.java) { card.copy(reserved = 0) }
        for (amount in listOf(0L, -1L, Long.MAX_VALUE)) {
            assertThrows(IllegalArgumentException::class.java) { card.approvePayment(amount) }
            assertThrows(IllegalArgumentException::class.java) { card.confirmRepayment(amount) }
        }
    }

    @Test fun overdueStartsAfterReturnDayInIndiaAndEndsOnFullSettlement() {
        val paid = card.approvePayment(10).endAccess().confirmRepayment(9)
        val deadline = AccessPolicy.indiaMidnight(21_001)
        assertFalse(paid.grant.overdue(21_000, deadline - 1))
        assertTrue(paid.grant.overdue(21_000, deadline))
        assertFalse(paid.confirmRepayment(1).grant.overdue(21_000, deadline))
    }
}
