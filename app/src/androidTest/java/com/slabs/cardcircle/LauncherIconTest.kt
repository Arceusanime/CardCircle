package com.slabs.cardcircle

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherIconTest {
    @Test fun bothIconsRenderTheWhiteMarkAndGraphiteBackground() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        for (resource in listOf(R.mipmap.ic_launcher, R.mipmap.ic_launcher_round)) {
            val icon = requireNotNull(context.getDrawable(resource))
            val size = icon.intrinsicWidth.coerceAtLeast(48)
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            icon.setBounds(0, 0, size, size)
            icon.draw(Canvas(bitmap))
            val pixels = IntArray(size * size)
            bitmap.getPixels(pixels, 0, size, 0, 0, size, size)
            assertTrue(pixels.count { it == Color.WHITE } > pixels.size / 20)
            assertTrue(pixels.count { it == context.getColor(R.color.launcher_graphite) } > pixels.size / 5)
        }
    }
}
