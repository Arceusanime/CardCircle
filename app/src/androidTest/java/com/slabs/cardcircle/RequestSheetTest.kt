package com.slabs.cardcircle

import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.slabs.cardcircle.feature.access.*
import com.slabs.cardcircle.feature.access.domain.AccessPolicy
import com.slabs.cardcircle.feature.identity.CardCircleId
import com.slabs.cardcircle.feature.wallet.Finish
import com.slabs.cardcircle.feature.wallet.MaskedPreview
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.atomic.AtomicReference

// Test-only UI fixture. No Firebase client, account data or writes.
class RequestSheetTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private fun nodes(root: AccessibilityNodeInfo): Sequence<AccessibilityNodeInfo> = sequence {
        yield(root)
        for (index in 0 until root.childCount) root.getChild(index)?.let { yieldAll(nodes(it)) }
    }

    private fun waitFor(label: String, condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 8000
        while (SystemClock.uptimeMillis() < deadline) {
            if (condition()) return
            SystemClock.sleep(150)
        }
        fail("Timed out waiting for $label")
    }

    private fun find(predicate: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? =
        instrumentation.uiAutomation.rootInActiveWindow?.let { nodes(it).firstOrNull(predicate) }

    private fun fill(index: Int, value: String) {
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        }
        waitFor("input $index") {
            val root = instrumentation.uiAutomation.rootInActiveWindow ?: return@waitFor false
            nodes(root).filter { it.isEditable }.elementAtOrNull(index)
                ?.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args) == true
        }
    }

    private fun click(id: Int) {
        val label = instrumentation.targetContext.getString(id)
        waitFor(label) {
            var node = find { it.text?.toString().equals(label, true) }
            while (node != null && !node.isClickable) node = node.parent
            node?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        }
    }

    @Test fun rejectsOverLimitAndSubmitsExactPaiseAndReturnDate() {
        val result = AtomicReference<RequestTerms>()
        val now = System.currentTimeMillis()
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    MaterialTheme {
                        RequestSheet(MaskedPreview(CardCircleId("CC-ABCD1234"), "Test", Finish.Gold,
                            "0042", 12345L), "Test only", now, SendStatus.Idle, {}, result::set)
                    }
                }
            }
            fill(0, "123.46")
            waitFor("amount error") { find { it.text?.toString() ==
                instrumentation.targetContext.getString(R.string.access_amount_error) } != null }
            fill(0, "123.45")
            fill(1, "Test only")
            click(R.string.access_return)
            click(android.R.string.ok)
            click(R.string.access_send)
            waitFor("submission callback") { result.get() != null }
            assertEquals(RequestTerms(12345L, "Test only", AccessPolicy.indiaDay(now) + 1), result.get())
        }
    }
}

