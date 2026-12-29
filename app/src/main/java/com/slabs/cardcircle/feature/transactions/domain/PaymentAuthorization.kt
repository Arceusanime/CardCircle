package com.slabs.cardcircle.feature.transactions.domain

import com.slabs.cardcircle.feature.access.domain.AccessPolicy

internal data class PaymentTerms(val merchant: String, val amountPaise: Long) {
    init {
        require(merchant.isNotBlank() && merchant == merchant.trim())
        require(amountPaise in 1L..10_000_000L)
    }
}

/** Bind the confirmation to the request seen before the device prompt.
 * Server-side authorization and atomic state checks are also required.
 */
internal data class PaymentAuthorization(
    val id: String,
    val grantId: String,
    val owner: String,
    val member: String,
    val terms: PaymentTerms,
    val grantedAtMs: Long,
    val requestedAtMs: Long
) {
    init {
        require(id.isNotBlank() && grantId.isNotBlank())
        require(owner.isNotBlank() && member.isNotBlank() && owner != member)
        require(grantedAtMs in 0L..(Long.MAX_VALUE - 86_400_000L))
        require(requestedAtMs in grantedAtMs until AccessPolicy.grantUntilMs(grantedAtMs))
    }

    val expiresAtMs: Long
        get() = requestedAtMs + minOf(300_000L, AccessPolicy.grantUntilMs(grantedAtMs) - requestedAtMs)

    fun canApprove(
        actor: String,
        current: PaymentAuthorization,
        pending: Boolean,
        grantActive: Boolean,
        unusedPaise: Long,
        nowMs: Long
    ): Boolean = actor == owner && this == current && pending && grantActive &&
        nowMs in requestedAtMs until expiresAtMs && terms.amountPaise <= unusedPaise
}

