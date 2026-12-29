package com.slabs.cardcircle.feature.circles

import org.junit.Assert.*
import org.junit.Test

class MembershipTest {
    private val rows = listOf(
        Membership("one", "A", "A"), Membership("one", "A", "B"),
        Membership("two", "A", "A"), Membership("three", "B", "A")
    )

    @Test fun onlyCreatorGetsRosterAndCirclesStaySeparate() {
        assertEquals(mapOf("one" to listOf("A", "B"), "two" to listOf("A")), rows.rostersFor("A"))
        assertFalse(rows.rostersFor("B").containsKey("one"))
    }

    @Test fun joinedOmitsOwnedAndOtherPeople() {
        assertEquals(listOf(rows[1]), rows.joinedBy("B"))
        assertEquals(listOf(rows.last()), rows.joinedBy("A"))
        assertTrue(rows.joinedBy("C").isEmpty())
    }
}
