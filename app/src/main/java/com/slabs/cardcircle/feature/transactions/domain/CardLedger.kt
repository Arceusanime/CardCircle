package com.slabs.cardcircle.feature.transactions.domain

import com.slabs.cardcircle.feature.access.domain.AccessPolicy

/** All amounts are integer paise. Repayments restore the card, never the grant's spending allowance. */
internal data class GrantLedger(
    val approved: Long,
    val spent: Long,
    val repaid: Long,
    val closed: Boolean
) {
    init {
        require(approved in 1L..10_000_000L)
        require(spent in 0L..approved && repaid in 0L..spent)
    }

    val reserved: Long get() = if (closed) 0L else approved - spent
    val outstanding: Long get() = spent - repaid

    fun overdue(returnDay: Long, nowMs: Long) =
        outstanding > 0L && AccessPolicy.indiaDay(nowMs) > returnDay
}

/** Snapshot of the card totals and the single grant touched by a transaction.
 * The repository must read both from the same transaction and check participant identity.
 */
internal data class CardLedger(
    val limit: Long,
    val reserved: Long,
    val outstanding: Long,
    val grant: GrantLedger
) {
    init {
        require(limit > 0 && reserved in grant.reserved..limit)
        require(outstanding in grant.outstanding..(limit - reserved))
    }

    val available: Long get() = limit - reserved - outstanding

    fun approvePayment(amount: Long): CardLedger {
        require(amount in 1L..grant.reserved)
        return copy(reserved = reserved - amount, outstanding = outstanding + amount,
            grant = grant.copy(spent = grant.spent + amount))
    }

    fun endAccess(): CardLedger {
        require(!grant.closed)
        return copy(reserved = reserved - grant.reserved, grant = grant.copy(closed = true))
    }

    fun confirmRepayment(amount: Long): CardLedger {
        require(amount in 1L..grant.outstanding)
        return copy(outstanding = outstanding - amount, grant = grant.copy(repaid = grant.repaid + amount))
    }
}

