package com.slabs.cardcircle.navigation

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs

internal fun dockDirection(dx: Float, dy: Float, threshold: Float): Boolean? =
    if (abs(dy) >= threshold && abs(dy) > abs(dx)) dy < 0 else null

// Observe without consuming movement, including pages too short to scroll.
internal fun Modifier.dockGestures(page: Destination, onCompact: (Boolean) -> Unit) =
    pointerInput(page) {
        val threshold = maxOf(viewConfiguration.touchSlop, 18.dp.toPx())
        awaitEachGesture {
            val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var anchor = first.position
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val pointer = event.changes.singleOrNull() ?: break
                if (!pointer.pressed || pointer.id != first.id) break
                val delta = pointer.position - anchor
                val compact = dockDirection(delta.x, delta.y, threshold) ?: continue
                onCompact(compact)
                anchor = pointer.position
            }
        }
    }
