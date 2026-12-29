package com.slabs.cardcircle.feature.wallet

import java.security.SecureRandom
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

internal enum class Finish(val key: String) {
    Graphite("graphite"), Platinum("platinum"), Gold("gold"),
    RoseGold("rose_gold"), MidnightBlue("midnight_blue")
}

private val nicknamePattern = Regex("""[^\p{C}\p{N}\p{Zl}\p{Zp}]*\p{L}[^\p{C}\p{N}\p{Zl}\p{Zp}]*""")
internal fun validNickname(text: String) = nicknamePattern.matches(text)

internal data class CardDraft(val nickname: String, val finish: Finish, val limitPaise: Long) {
    init { require(validNickname(nickname) && limitPaise > 0) }
}

internal data class WalletCard(
    val id: String, val nickname: String, val finish: Finish, val ending: String, val frozen: Boolean,
    val limitPaise: Long? = null, val reservedPaise: Long = 0
) {
    init {
        require(reservedPaise in 0L..(limitPaise ?: 0L))
        require(validNickname(nickname))
        require(ending.matches(Regex("[0-9]{4}")))
    }
}

internal val WalletCard.availablePaise: Long? get() = limitPaise?.minus(reservedPaise)

internal sealed interface CardChange {
    data class Edit(val draft: CardDraft) : CardChange
    data class SetFrozen(val frozen: Boolean) : CardChange
}

internal fun WalletCard.patch(change: CardChange): Map<String, Any> = when (change) {
    is CardChange.Edit -> {
        require(change.draft.limitPaise >= reservedPaise)
        val name = change.draft.nickname.trim()
        require(name != nickname || finish != change.draft.finish || limitPaise != change.draft.limitPaise)
        mapOf("nickname" to name, "finish" to change.draft.finish.key, "limitPaise" to change.draft.limitPaise)
    }
    is CardChange.SetFrozen -> {
        require(frozen != change.frozen)
        mapOf("status" to if (change.frozen) "frozen" else "active")
    }
}

// Never render restricted values in logs.
internal class GeneratedDemo private constructor(
    val ending: String, val demoId: String, val demoExpiry: String, val demoCode: String, val holder: String? = null
) {
    override fun toString() = "GeneratedDemo(redacted)"

    companion object {
        private val random = SecureRandom()

        private fun letters() = buildString {
            repeat(4) { append('A' + random.nextInt(26)) }
        }

        const val PREFIX = "00000000"

        fun validated(ending: String, id: String, expiry: String, code: String, holder: String? = null): GeneratedDemo {
            require(ending.matches(Regex("[0-9]{4}")))
            require(expiry.matches(Regex("SIM-(0[1-9]|1[0-2])/[0-9]{2}")))
            if (holder == null) {
                require(id.matches(Regex("DEMO-[A-Z]{4}-[A-Z]{4}-$ending")))
                require(code.matches(Regex("SIM-[A-Z]{4}")))
            } else {
                require(validNickname(holder) && holder.length <= 80)
                require(id.matches(Regex("DEMO-${PREFIX}[0-9]{4}$ending")))
                require(code.matches(Regex("SIM-[0-9]{3}")))
            }
            return GeneratedDemo(ending, id, expiry, code, holder)
        }

        fun manual(suffix: String, expiry: String, code: String, holder: String): GeneratedDemo {
            require(suffix.matches(Regex("[0-9]{8}")))
            return validated(suffix.takeLast(4), "DEMO-$PREFIX$suffix", "SIM-$expiry", "SIM-$code", holder.trim())
        }

        fun automatic(holder: String): GeneratedDemo {
            val suffix = random.nextInt(100_000_000).toString().padStart(8, '0')
            val code = random.nextInt(1000).toString().padStart(3, '0')
            return manual(suffix, futureExpiry(), code, holder)
        }

        fun generate(): GeneratedDemo {
            val ending = random.nextInt(10000).toString().padStart(4, '0')
            return GeneratedDemo(ending, "DEMO-${letters()}-${letters()}-$ending", "SIM-${futureExpiry()}", "SIM-${letters()}")
        }

        private fun futureExpiry(): String {
            val date = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.ROOT)
            date.add(Calendar.YEAR, 3)
            return String.format(Locale.ROOT, "%02d/%02d",
                date.get(Calendar.MONTH) + 1, date.get(Calendar.YEAR) % 100)

        }
    }
}

internal fun freeCardSlot(occupied: (String) -> Boolean): String? =
    (1..10).map(Int::toString).firstOrNull { !occupied(it) }
