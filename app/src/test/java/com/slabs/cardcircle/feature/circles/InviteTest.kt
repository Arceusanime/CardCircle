package com.slabs.cardcircle.feature.circles

import com.slabs.cardcircle.feature.identity.CardCircleId
import org.junit.Assert.*
import org.junit.Test

class InviteTest {
    private val owner = CardCircleId("CC-ABCDEFGH")

    @Test fun validRecipientKeepsExactCode() {
        assertEquals("CC-1234567A", inviteRecipient(" CC-1234567A ", owner)?.value)
    }

    @Test fun rejectsSelfAndMalformedIds() {
        for (input in listOf("", owner.value, "CC-1234567a", "CC-1234567", "CC-123456789", "CC-12 45678")) {
            assertNull(inviteRecipient(input, owner))
        }
    }

    @Test fun sameNameAndSuffixStillDistinguishable() {
        val first = OwnedCircle("12345", "Friends", "friends")
        val second = first.copy(id = "22345")
        val all = listOf(first, second)
        assertNotEquals(first.displayLabel(all), second.displayLabel(all))
        assertEquals("Friends", first.displayLabel(listOf(first)))
    }
}
