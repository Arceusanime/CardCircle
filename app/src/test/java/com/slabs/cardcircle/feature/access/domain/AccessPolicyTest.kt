package com.slabs.cardcircle.feature.access.domain

import org.junit.Assert.*
import org.junit.Test

class AccessPolicyTest {
    private val policy = AccessPolicy
    private val day = 86_400_000L
    private val midnight = 20_000 * day - 19_800_000L

    @Test fun cardLimitIsIndependentOfRequestCap() {
        assertEquals(10_000_001L, policy.limitPaise("100000.01"))
        assertEquals(Long.MAX_VALUE, policy.limitPaise("92233720368547758.07"))
        assertNull(policy.limitPaise("92233720368547758.08"))
        assertNull(policy.limitPaise("0"))
    }

    @Test fun amountsUseExactPaise() {
        assertEquals(1L, policy.amountPaise("0.01"))
        assertEquals(1230L, policy.amountPaise(" 12.3 "))
        assertEquals(10_000_000L, policy.amountPaise("100000.00"))
    }

    @Test fun rejectsInvalidAmountsWithoutRounding() {
        listOf("", "0", "-1", "1.001", "1e2", "100000.01", "9".repeat(40))
            .forEach { assertNull(policy.amountPaise(it)) }
    }

    @Test fun reasonsCountUnicodeCodePointsAfterTrimming() {
        assertNull(policy.reason("  "))
        val reason = "\uD83D\uDC4B".repeat(200)
        assertEquals(reason, policy.reason(" $reason "))
        assertNull(policy.reason(reason + "x"))
    }

    @Test fun returnDatesRollOverAtIndiaMidnight() {
        assertTrue(policy.validReturnDay(20_000, midnight - 1))
        assertFalse(policy.validReturnDay(20_000, midnight))
        assertTrue(policy.validReturnDay(20_001, midnight))
        assertTrue(policy.validReturnDay(20_090, midnight))
        assertFalse(policy.validReturnDay(20_091, midnight))
    }

    @Test fun pendingDeadlineRespectsBothLimits() {
        assertEquals(midnight + day, policy.pendingUntilMs(midnight, 20_001))
        assertEquals(midnight + day, policy.pendingUntilMs(midnight + 1, 20_000))
    }

    @Test fun approvalStartsANewFullDay() {
        val approval = midnight + day - 1
        assertEquals(approval + day, policy.grantUntilMs(approval))
    }
}
