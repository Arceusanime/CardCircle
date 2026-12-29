package com.slabs.cardcircle.feature.access

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.slabs.cardcircle.feature.access.domain.AccessPolicy
import com.slabs.cardcircle.feature.identity.CardCircleId
import com.slabs.cardcircle.feature.wallet.SharingRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import kotlin.coroutines.coroutineContext

internal class ReservationRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val sharing: SharingRepository
) {
    suspend fun refresh(owner: CardCircleId): Boolean {
        val uid = checkNotNull(auth.currentUser?.uid)
        val holds = db.collection("accessRequests").whereEqualTo("ownerCode", owner.value)
            .whereEqualTo("held", true).get(Source.SERVER).await()
        if (holds.isEmpty) return true
        val circles = sharing.editTargets(owner)
        var complete = true
        for (hold in holds.documents) {
            coroutineContext.ensureActive()
            if (auth.currentUser?.uid != uid) return false
            try {
                releaseIfInactive(uid, owner, hold.reference, circles)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // One inaccessible or concurrently edited card must not block the others.
                complete = false
            }
        }
        return complete
    }

    private suspend fun releaseIfInactive(
        uid: String, owner: CardCircleId, ref: DocumentReference, circles: List<DocumentReference>
    ) {
        db.runTransaction { tx ->
            val request = tx.get(ref)
            if (request.getBoolean("held") != true) return@runTransaction false
            check(request.getString("ownerCode") == owner.value && request.getString("status") == "approved")
            val cardId = checkNotNull(request.getString("cardId"))
            val card = tx.get(db.collection("walletCards").document(cardId))
            check(card.getString("ownerCode") == owner.value)
            val issued = checkNotNull(request.getTimestamp("issuedAt"))
            val approved = checkNotNull(request.getTimestamp("decidedAt")).toDate().time
            val group = checkNotNull(request.getString("circleId"))
            val member = checkNotNull(request.getString("memberCode"))
            // Client time only selects candidates. Rules recheck expiry against server time.
            val expired = System.currentTimeMillis() >= AccessPolicy.grantUntilMs(approved)
            if (!expired && card.getString("status") == "active" &&
                card.getTimestamp("frozenAt")?.let { it >= issued } != true) {
                val circle = db.collection("circles").document(group)
                if (tx.get(circle).getString("status") == "active") {
                    val membership = tx.get(db.collection("circleMembers").document(group + "_" + member))
                    val link = tx.get(circle.collection("cardLinks").document(cardId))
                    if (membership.getString("status") == "active" &&
                        checkNotNull(membership.getTimestamp("joinedAt")) <= issued &&
                        link.exists() && link.getTimestamp("linkedAt")?.let { it > issued } != true
                    ) return@runTransaction false
                }
            }
            val held = checkNotNull(card.getLong("reservedPaise"))
            val amount = checkNotNull(request.getLong("amountPaise"))
            val limit = checkNotNull(card.getLong("limitPaise"))
            require(amount in 1L..held && held <= limit)
            val remaining = held - amount
            val linked = circles.filter { tx.get(it.collection("cardLinks").document(cardId)).exists() }
            check(auth.currentUser?.uid == uid)
            tx.update(ref, "status", "released", "held", false, "releasedAt", FieldValue.serverTimestamp())
            tx.update(card.reference, "reservationId", ref.id, "reservedPaise", remaining)
            linked.forEach {
                tx.update(it.collection("cardPreviews").document(cardId), "availablePaise", limit - remaining)
            }
            true
        }.await()
    }
}
