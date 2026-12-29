package com.slabs.cardcircle.feature.profile

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplayNameTest {
    @Test fun reviewStartsWithGoogleNameAndNeverSubstitutesEmail() {
        val profile = Profile(" Alex ", "private@example.test", null, null, null)
        assertTrue(reviewDraft(profile) == "Alex")
        assertTrue(reviewDraft(profile.copy(fullName = null)).isEmpty())
        assertTrue(reviewDraft(profile.copy(displayName = "Sam")) == "Sam")
    }
    @Test fun savedNameTakesPrecedenceOverGoogle() {
        assertTrue(sharedName("Sam", "Samuel") == "Sam")
        assertTrue(sharedName(null, " Samuel ") == "Samuel")
        assertTrue(sharedName(null, "  ") == null)
    }
    @Test fun supportsMultilingualNames() {
        for (name in listOf("ವಿಕಾಸ್", "Ana María", "O’Neil", "Vikas N")) {
            assertTrue(validDisplayName(name))
        }
    }

    @Test fun rejectsBlankNames() {
        listOf("", "  ", "\u00a0").forEach { assertFalse(validDisplayName(it)) }
    }

    @Test fun rejectsHiddenControlsAndLineBreaks() {
        listOf("a\nb", "a\u202eb", "a\u2028b", "\u0000").forEach {
            assertFalse(validDisplayName(it))
        }
    }
}
