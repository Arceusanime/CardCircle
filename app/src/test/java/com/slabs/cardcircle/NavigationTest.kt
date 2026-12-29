package com.slabs.cardcircle.navigation

import org.junit.Assert.*
import org.junit.Test

class NavigationTest {
    @Test fun verticalMotionCollapsesAndReverses() {
        assertEquals(true, dockDirection(2f, -18f, 18f))
        assertEquals(false, dockDirection(-1f, 24f, 18f))
    }

    @Test fun tapsJitterAndHorizontalDragsKeepCurrentDock() {
        assertNull(dockDirection(0f, 0f, 18f))
        assertNull(dockDirection(0f, -17f, 18f))
        assertNull(dockDirection(45f, 24f, 18f))
    }
    @Test fun expandedDockGroupsAndBackPaths() {
        val groups = listOf(
            listOf(Destination.Cards, Destination.AddCard, Destination.Shared),
            listOf(Destination.Circles, Destination.AddCircle, Destination.Joined),
            listOf(Destination.Requests, Destination.Pending, Destination.Expired)
        )
        assertEquals(groups.map { it.first() }, Destination.Home.options)
        groups.forEach { group ->
            group.forEach { page ->
                assertEquals(group, page.options)
                assertEquals(group.first(), page.section)
                assertEquals(if (page == group.first()) Destination.Home else group.first(), page.parent)
            }
        }
    }

    @Test fun tabsReturnHome() {
        assertEquals(4, Destination.tabs.distinct().size)
        assertNull(Destination.Home.parent)
        Destination.tabs.drop(1).forEach { assertEquals(Destination.Home, it.parent) }
    }

    @Test fun themeReturnsToProfile() {
        assertEquals(Destination.Profile, Destination.Theme.parent)
    }

    @Test fun searchMatchesTrimmedText() {
        val labels = Destination.entries.associateWith { it.name }.toMutableMap()
        labels[Destination.AddCircle] = "Add circle"
        labels[Destination.Joined] = "Joined circles"
        assertEquals(listOf(Destination.Circles, Destination.AddCircle, Destination.Joined),
            matchingDestinations(" IRC ", labels))
        assertEquals(listOf(Destination.AddCircle), matchingDestinations("add circle", labels))
        assertTrue(matchingDestinations("missing", labels).isEmpty())
        assertEquals(Destination.entries.toList(), matchingDestinations(" ", labels))
    }
}
