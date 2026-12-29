package com.slabs.cardcircle.feature.wallet

import org.junit.Assert.*
import org.junit.Test

class WalletCardTest {
    @Test fun visibleDeckCapsAtThreeAndWrapsThroughEveryCard() {
        for (count in 1..10) {
            val cards = (1..count).toList()
            for (index in cards.indices) {
                val visible = cards.visibleDeck(index)
                assertEquals(minOf(count, 3), visible.size)
                assertEquals(visible.indices.map { cards[(index + it) % count] }, visible)
            }
        }
    }
    @Test fun shortDragReturnsAndFanPreservesSwipeDirection() {
        val zero = androidx.compose.ui.geometry.Offset.Zero
        assertEquals(zero, fanDirection(androidx.compose.ui.geometry.Offset(8f, -8f), 100f))
        for ((x,y) in listOf(1 to 0, -1 to 0, 0 to -1, 0 to 1, -1 to 1, 1 to -1)) {
            val result = fanDirection(androidx.compose.ui.geometry.Offset(x * 35f, y * 35f), 100f)
            assertEquals(1f, result.getDistance(), .001f)
            assertEquals(x.toFloat(), kotlin.math.sign(result.x), .001f)
            assertEquals(y.toFloat(), kotlin.math.sign(result.y), .001f)
        }
    }
    @Test fun deckCyclesBeyondThreeVisibleCards() {
        val cards = (1..10).toList()
        assertEquals(cards, cards.indices.map { cards.deckAt(it).first() })
        assertEquals(1, cards.deckAt(1).last())
        assertEquals(listOf(10, 1, 2), cards.deckAt(9).take(3))
    }
    @Test fun previewContainsOnlyMaskedFields() {
        val owner = com.slabs.cardcircle.feature.identity.CardCircleId("CC-ABCD1234")
        assertEquals(mapOf("ownerCode" to owner.value, "nickname" to "Travel", "finish" to "gold",
            "ending" to "0012", "availablePaise" to 350L), card.copy(reservedPaise = 150L).preview(owner).fields())
        assertTrue("availablePaise" !in card.copy(limitPaise = null).preview(owner).fields())
        assertTrue(runCatching { MaskedPreview(owner, "Trip", Finish.Gold, "123456") }.isFailure)
    }
    @Test fun reservationIsTheFloorForLimitEdits() {
        val held = card.copy(reservedPaise = 500L)
        assertEquals(0L, held.availablePaise)
        assertTrue(runCatching { held.patch(CardChange.Edit(CardDraft("Trip", Finish.Gold, 499L))) }.isFailure)
    }

    @Test fun legacyCardCanSetOnlyItsLimit() {
        val legacy = card.copy(limitPaise = null)
        val edit = CardChange.Edit(CardDraft(card.nickname, card.finish, 250L))
        assertEquals(250L, legacy.patch(edit)["limitPaise"])
        assertTrue(runCatching { CardDraft(card.nickname, card.finish, 0L) }.isFailure)
    }

    private val card = WalletCard("id", "Travel", Finish.Gold, "0012", false, 500L)

    @Test fun editOnlyChangesStyleAndRejectsNoOp() {
        val change = CardChange.Edit(CardDraft(" Trip ", Finish.Graphite, 500L))
        assertEquals(mapOf("nickname" to "Trip", "finish" to "graphite", "limitPaise" to 500L), card.patch(change))
        assertEquals(card.patch(change), card.copy(frozen = true).patch(change))
        assertTrue(runCatching { card.patch(CardChange.Edit(CardDraft(" Travel ", Finish.Gold, 500L))) }.isFailure)
    }

    @Test fun freezeAndUnfreezeOnlyChangeStatus() {
        assertEquals(mapOf("status" to "frozen"), card.patch(CardChange.SetFrozen(true)))
        assertEquals(mapOf("status" to "active"), card.copy(frozen = true).patch(CardChange.SetFrozen(false)))
        assertTrue(runCatching { card.patch(CardChange.SetFrozen(false)) }.isFailure)
    }

    @Test fun restrictedReadValidatesEndingAndSyntheticFormat() {
        val id = "DEMO-ABCD-EFGH-0012"
        fun read(value: String = id, expiry: String = "SIM-12/29", code: String = "SIM-ABCD") =
            GeneratedDemo.validated("0012", value, expiry, code)
        assertEquals(id, read().demoId)
        assertFalse(read().toString().contains(id))
        assertTrue(runCatching { read(id.dropLast(1) + "3") }.isFailure)
        assertTrue(runCatching { read(expiry = "SIM-13/29") }.isFailure)
        assertTrue(runCatching { read(code = "123") }.isFailure)
    }

    @Test fun generatedFieldsFollowDemoContract() {
        repeat(100) {
            val demo = GeneratedDemo.generate()
            assertTrue(demo.ending.matches(Regex("[0-9]{4}")))
            assertTrue(demo.demoId.matches(Regex("DEMO-[A-Z]{4}-[A-Z]{4}-" + demo.ending)))
            assertTrue(demo.demoExpiry.matches(Regex("SIM-(0[1-9]|1[0-2])/[0-9]{2}")))
            assertTrue(demo.demoCode.matches(Regex("SIM-[A-Z]{4}")))
            assertEquals("GeneratedDemo(redacted)", demo.toString())
        }
    }

    @Test fun nicknamesRejectNumbersAndControls() {
        listOf("", "   ", "!!!", "Visa 12", "1234567890123456", "a\nb", "X\u200b", "A\u0661")
            .forEach { assertFalse(validNickname(it)) }
        listOf("Family", "Road trips", "ಕುಟುಂಬ", "Café").forEach { assertTrue(validNickname(it)) }
    }

    @Test fun finishingKeysMatchRules() {
        assertEquals(listOf("graphite","platinum","gold","rose_gold","midnight_blue"),
            Finish.entries.map { it.key })
    }

    @Test fun releasedSlotsAreReusedAndTenIsTheLimit() {
        assertEquals("1", freeCardSlot { false })
        assertEquals("4", freeCardSlot { it != "4" })
        assertEquals("10", freeCardSlot { it != "10" })
        assertNull(freeCardSlot { true })
    }

    @Test fun manualDemoRetainsLeadingZerosAndRedactsDetails() {
        val demo = GeneratedDemo.manual("00120042", "05/32", "007", "  Alex  ")
        assertEquals("0042", demo.ending)
        assertEquals("DEMO-0000000000120042", demo.demoId)
        assertEquals("SIM-007", demo.demoCode)
        assertEquals("Alex", demo.holder)
        assertEquals("GeneratedDemo(redacted)", demo.toString())
    }

    @Test fun manualRejectsForeignNumbersAndMixedFormats() {
        fun invalid(suffix: String = "00120042", expiry: String = "05/32",
                    code: String = "123", holder: String = "Alex") =
            assertTrue(runCatching { GeneratedDemo.manual(suffix, expiry, code, holder) }.isFailure)
        invalid("1234567890123456")
        invalid("0000000")
        invalid("1234ABCD")
        invalid(expiry = "13/32")
        invalid(code = "1234")
        invalid(holder = "Alex 123")
        invalid(holder = "A".repeat(81))
        assertTrue(runCatching {
            GeneratedDemo.validated("0042", "DEMO-1111111100120042", "SIM-05/32", "SIM-123", "Alex")
        }.isFailure)
    }

    @Test fun automaticDemoUsesSameRestrictedFormat() {
        repeat(50) {
            val demo = GeneratedDemo.automatic("Alex")
            assertTrue(demo.demoId.matches(Regex("DEMO-00000000[0-9]{8}")))
            assertTrue(demo.demoCode.matches(Regex("SIM-[0-9]{3}")))
            assertTrue(demo.demoId.endsWith(demo.ending))
        }
    }
}