package com.slabs.cardcircle.feature.identity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardCircleIdTest {
    @Test fun generatesOnlyApprovedCharacters() {
        repeat(1000) {
            val id = CardCircleId.candidate().value
            assertEquals(11, id.length)
            assertTrue(id.startsWith("CC-"))
            assertTrue(id.drop(3).all { it in 'A'..'Z' || it in '0'..'9' })
        }
    }

    @Test fun preservesLeadingZeros() {
        assertEquals("CC-0000000A", CardCircleId("CC-0000000A").value)
    }

    @Test fun rejectsMalformedOrUnsafeKeys() {
        listOf("", "cc-ABCDEFGH", "CC-ABC1234", "CC-ABC123456", "CC-ABCD/EFG",
            "CC-1234567a", "CC-ABC12345\n", "CC-1234567０").forEach { input ->
            assertTrue(runCatching { CardCircleId(input) }.exceptionOrNull() is IllegalArgumentException)
        }
    }
}
