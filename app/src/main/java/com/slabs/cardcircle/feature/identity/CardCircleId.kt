package com.slabs.cardcircle.feature.identity

import java.security.SecureRandom

/** A valid format alone does not establish ownership. */
@JvmInline
internal value class CardCircleId(val value: String) {
    init {
        require(format.matches(value)) { "Invalid CardCircle ID format" }
    }

    companion object {
        private const val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
        private val format = Regex("CC-[A-Z0-9]{8}")
        private val random = SecureRandom()

        fun candidate(): CardCircleId = CardCircleId(buildString(11) {
            append("CC-")
            repeat(8) { append(alphabet[random.nextInt(alphabet.length)]) }
        })
    }
}
