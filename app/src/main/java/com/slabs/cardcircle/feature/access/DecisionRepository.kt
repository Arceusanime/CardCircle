package com.slabs.cardcircle.feature.access

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.slabs.cardcircle.feature.identity.CardCircleId
import com.slabs.cardcircle.feature.wallet.SharingRepository
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

internal enum class AccessDecision(val status: String) {
    Approve("approved"), Reject("rejected"), Cancel("cancelled"), Revoke("revoked");

    fun allowed(request: AccessRequest, actor: String, now: Long): Boolean {
        val state = request.stateAt(now)
        return when (this) {
            Cancel -> actor == request.member && state == "pending"
            Approve, Reject -> actor == request.owner && state == "pending"
            Revoke -> actor == request.owner && state == "approved"
        }
    }

    fun newReservation(held: Long, limit: Long, amount: Long): Long {
        require(held in 0L..limit && amount > 0)
        return when (this) {
            Approve -> { require(amount <= limit - held); held + amount }
            Revoke -> { require(amount <= held); held - amount }
            else -> error("No reservation for this decision")
        }
    }
}

internal class DecisionRepository @Inject constructor(
    private val db: FirebaseFirestore, private val auth: FirebaseAuth, private val sharing: SharingRepository
) {
    suspend fun decide(user: CardCircleId, item: AccessRequest, action: AccessDecision) {
        val uid = checkNotNull(auth.currentUser?.uid)
        check(action.allowed(item, user.value, System.currentTimeMillis()))
        val approve = action == AccessDecision.Approve
        val revoke = action == AccessDecision.Revoke
        val groups = if (approve || revoke) sharing.editTargets(user) else emptyList()
        val ref = db.collection("accessRequests").document(item.id)
        val group = db.collection("circles").document(item.circle)
        val recipient = if (action == AccessDecision.Cancel) item.owner else item.member
        db.runTransaction { tx ->
            val request = tx.get(ref)
            check(request.getString("status") == item.status && request.getString("cardId") == item.card &&
                request.getString("ownerCode") == item.owner && request.getString("memberCode") == item.member &&
                request.getString("circleId") == item.circle && request.getLong("amountPaise") == item.amount)
            val name = checkNotNull(tx.get(group).getString("name"))
            val patch = mutableMapOf<String, Any>("status" to action.status)
            patch[if (revoke) "revokedAt" else "decidedAt"] = FieldValue.serverTimestamp()
            if (approve || revoke) {
                val wallet = db.collection("walletCards").document(item.card)
                val card = tx.get(wallet)
                check(card.getString("ownerCode") == user.value && card.getString("status") == "active")
                val limit = checkNotNull(card.getLong("limitPaise"))
                val held = action.newReservation(card.getLong("reservedPaise") ?: 0L, limit, item.amount)
                val linked = groups.filter { tx.get(it.collection("cardLinks").document(item.card)).exists() }
                check(linked.any { it.id == item.circle })
                tx.update(wallet, "reservationId", item.id, "reservedPaise", held)
                linked.forEach {
                    tx.update(it.collection("cardPreviews").document(item.card), "availablePaise", limit - held)
                }
                patch["held"] = approve
            }
            check(auth.currentUser?.uid == uid)
            tx.update(ref, patch)
            tx.accessNotice(db, item.id, action.status, recipient, user.value, item.circle, item.card, name)
            true
        }.await()
    }
}
