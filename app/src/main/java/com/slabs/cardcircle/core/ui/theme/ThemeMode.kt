package com.slabs.cardcircle.core.ui.theme

enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    fun isDark(systemDark: Boolean) = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK -> true
    }

    companion object {
        fun restore(value: String?) = entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}
