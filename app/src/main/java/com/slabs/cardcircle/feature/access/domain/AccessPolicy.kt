package com.slabs.cardcircle.feature.access.domain

/** Form checks and countdowns only. Firestore must independently authorize every read. */
internal object AccessPolicy {
    private const val DAY_MS = 86_400_000L
    private const val IST_OFFSET_MS = 19_800_000L
    private val rupees = Regex("[0-9]+(?:[.][0-9]{1,2})?")

    fun amountPaise(input: String): Long? = limitPaise(input)?.takeIf { it <= 10_000_000L }

    fun limitPaise(input: String): Long? {
        val value = input.trim()
        if (!rupees.matches(value)) return null
        val whole = value.substringBefore('.').toLongOrNull() ?: return null

        val fraction = value.substringAfter('.', "").padEnd(2, '0').toInt()
        if (whole > (Long.MAX_VALUE - fraction) / 100) return null
        return (whole * 100 + fraction).takeIf { it > 0 }
    }

    fun reason(input: String): String? =
        input.trim().takeIf { it.codePointCount(0, it.length) in 1..200 }

    // Civil day number since 1970-01-01, independent of the phone's time zone.
    fun indiaDay(nowMs: Long): Long = Math.floorDiv(nowMs + IST_OFFSET_MS, DAY_MS)

    fun indiaMidnight(day: Long): Long = day * DAY_MS - IST_OFFSET_MS

    fun validReturnDay(day: Long, nowMs: Long): Boolean {
        val today = indiaDay(nowMs)
        return day in (today + 1)..(today + 90)
    }

    fun pendingUntilMs(createdMs: Long, returnDay: Long): Long =
        minOf(createdMs + DAY_MS, (returnDay + 1) * DAY_MS - IST_OFFSET_MS)

    fun grantUntilMs(approvedMs: Long): Long = approvedMs + DAY_MS
}
