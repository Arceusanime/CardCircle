package com.slabs.cardcircle

import com.slabs.cardcircle.core.ui.components.DemoCardFace
import org.junit.Assert.*
import org.junit.Test

class DemoCardFaceTest {
    @Test fun artworkIsFullyMaskedByDefault() {
        val face = DemoCardFace("Sample", "Test")
        assertNull(face.ending)
        assertEquals(16, face.maskedNumber.count { it == '\u2022' })
    }

    @Test fun preservesLeadingZeroesInEnding() {
        val face = DemoCardFace("Sample", "Test", "0042")
        assertEquals("\u2022\u2022\u2022\u2022 \u2022\u2022\u2022\u2022 \u2022\u2022\u2022\u2022 0042", face.maskedNumber)
    }

    @Test fun rejectsInvalidEndings() {
        for (invalid in listOf("", "004", "12345", "0000".repeat(4), "0A42", " 042")) {
            assertThrows(IllegalArgumentException::class.java) { DemoCardFace("Sample", "Test", invalid) }
        }
    }

    @Test fun rejectsNumericCredentialInLabels() {
        assertThrows(IllegalArgumentException::class.java) { DemoCardFace("0000 0000 0000 0000", "Test") }
        assertThrows(IllegalArgumentException::class.java) { DemoCardFace("Sample", "0000-0000-0000-0000") }
    }
}

