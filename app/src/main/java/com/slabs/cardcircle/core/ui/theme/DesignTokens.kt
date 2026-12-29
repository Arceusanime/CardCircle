package com.slabs.cardcircle.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Spacing {
    val compact = 8.dp
    val inset = 16.dp
    val panel = 24.dp
    val section = 32.dp
}

object Controls {
    val buttonHeight = 52.dp
    val rowHeight = 60.dp
    val buttonShape = RoundedCornerShape(50)
    val buttonElevation = 4.dp
    val dialogElevation = 12.dp
}

internal val cardCircleShapes = Shapes(
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

internal val cardCircleType = Typography().let { base ->
    base.copy(
        headlineLarge = base.headlineLarge.copy(
            fontFamily = FontFamily.Serif, fontSize = 40.sp, lineHeight = 48.sp,
            letterSpacing = (-1).sp
        ),
        headlineMedium = base.headlineMedium.copy(
            fontFamily = FontFamily.Serif, fontSize = 30.sp, lineHeight = 38.sp,
            letterSpacing = (-0.5).sp
        ),
        bodyLarge = base.bodyLarge.copy(
            fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium,
            fontSize = 16.sp, lineHeight = 24.sp, letterSpacing = 0.sp
        ),
        labelLarge = base.labelLarge.copy(
            fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp, lineHeight = 22.sp, letterSpacing = 0.3.sp
        )
    )
}
