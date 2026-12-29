package com.slabs.cardcircle.feature.transactions.domain

import org.junit.Assert.*
import org.junit.Test

class PaymentAuthorizationTest {
    private val payment = PaymentAuthorization("p", "g", "owner", "member",
        PaymentTerms("Book shop", 100L), 0, 1_000L)

    @Test fun expiresAtFiveMinutesOrGrantEnd() {
        assertEquals(301_000L, payment.expiresAtMs)
        assertTrue(payment.canApprove("owner", payment, true, true, 100, 300_999))
        assertFalse(payment.canApprove("owner", payment, true, true, 100, 301_000))
        assertFalse(payment.canApprove("owner", payment, true, true, 100, 999))
        val late = payment.copy(requestedAtMs = 86_399_999L)
        assertEquals(86_400_000L, late.expiresAtMs)
        assertFalse(late.canApprove("owner", late, true, true, 100, 86_400_000))
        assertThrows(IllegalArgumentException::class.java) { payment.copy(requestedAtMs = 86_400_000L) }
    }

    @Test fun approvalCannotBeTransferredToAnotherRequestOrDifferentTerms() {
        for (other in listOf(payment.copy(id = "other"), payment.copy(grantId = "other"),
            payment.copy(member = "other"), payment.copy(terms = PaymentTerms("Cafe", 100)),
            payment.copy(terms = PaymentTerms("Book shop", 99)))) {
            assertFalse(payment.canApprove("owner", other, true, true, 100, 1001))
        }
    }

    @Test fun rechecksOwnerStateAndRemainingAllowance() {
        assertFalse(payment.canApprove("member", payment, true, true, 100, 1001))
        assertFalse(payment.canApprove("owner", payment, false, true, 100, 1001))
        assertFalse(payment.canApprove("owner", payment, true, false, 100, 1001))
        assertFalse(payment.canApprove("owner", payment, true, true, 99, 1001))
        assertThrows(IllegalArgumentException::class.java) { PaymentTerms(" ", 100) }
        assertThrows(IllegalArgumentException::class.java) { PaymentTerms("Shop", 0) }
    }
}
