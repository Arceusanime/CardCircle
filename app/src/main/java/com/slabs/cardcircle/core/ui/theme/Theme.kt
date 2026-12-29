package com.slabs.cardcircle.core.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val ink = Color(0xFF111111)
private val snow = Color(0xFFF7F8FA)
private val light = lightColorScheme(
    primary = ink, onPrimary = Color.White, background = snow, onBackground = ink,
    surface = Color.White, onSurface = ink, onSurfaceVariant = Color(0xFF595959),
    surfaceVariant = Color(0xFFEDEEF0), outline = Color(0xFF686868)
)
private val dark = darkColorScheme(
    primary = snow, onPrimary = ink, background = Color(0xFF101113), onBackground = snow,
    surface = Color(0xFF202124), onSurface = snow, onSurfaceVariant = Color(0xFFC4C5C9),
    surfaceVariant = Color(0xFF303135), outline = Color(0xFFB5B6BA)
)
@Composable
fun CardCircleTheme(darkMode: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkMode) dark else light, typography = cardCircleType, shapes = cardCircleShapes, content = content)
}

