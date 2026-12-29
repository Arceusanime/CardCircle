package com.slabs.cardcircle

import com.slabs.cardcircle.core.ui.theme.ThemeMode
import org.junit.Assert.*
import org.junit.Test

class ThemeModeTest {
    @Test fun systemTracksDevice() {
        assertTrue(ThemeMode.SYSTEM.isDark(true))
        assertFalse(ThemeMode.SYSTEM.isDark(false))
    }

    @Test fun explicitChoicesIgnoreDevice() {
        for (device in listOf(true, false)) {
            assertTrue(ThemeMode.DARK.isDark(device))
            assertFalse(ThemeMode.LIGHT.isDark(device))
        }
    }

    @Test fun restoresSavedValuesAndDefaultsSafely() {
        ThemeMode.entries.forEach { assertEquals(it, ThemeMode.restore(it.name)) }
        assertEquals(ThemeMode.SYSTEM, ThemeMode.restore(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.restore("unknown"))
    }
}
