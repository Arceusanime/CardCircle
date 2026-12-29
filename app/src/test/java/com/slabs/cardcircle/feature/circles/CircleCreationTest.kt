package com.slabs.cardcircle.feature.circles

import org.junit.Assert.*
import org.junit.Test

class CircleCreationTest {
    @Test fun namesIgnoreCaseAndOuterWhitespaceOnly() {
        assertEquals(circleNameKey("Reva"), circleNameKey("  rEVa  "))
        assertNotEquals(circleNameKey("Study group"), circleNameKey("Study  group"))
    }
    @Test fun firstFreeSlotIncludesArchivedGaps() {
        assertEquals("1", availableSlot { false })
        assertEquals("3", availableSlot { it != "3" })
        assertEquals("5", availableSlot { it != "5" })
        assertNull(availableSlot { true })
    }

    @Test fun descriptionIsOptionalAndNameCanBeUnicode() {
        assertEquals("", CircleDraft("ಕುಟುಂಬ", "", "family").description)
    }

    @Test fun invalidDraftsAreRejected() {
        for (name in listOf("", "   ", "a\nb")) {
            assertThrows(IllegalArgumentException::class.java) { CircleDraft(name, "", "family") }
        }
        assertThrows(IllegalArgumentException::class.java) { CircleDraft("Friends", "", "../") }
    }
}
