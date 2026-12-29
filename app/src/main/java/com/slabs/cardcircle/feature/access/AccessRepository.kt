package com.slabs.cardcircle.feature.access

import com.google.firebase.Timestamp
import com.slabs.cardcircle.feature.wallet.GeneratedDemo
import com.google.firebase.firestore.*
import com.slabs.cardcircle.feature.access.domain.AccessPolicy
import com.slabs.cardcircle.feature.identity.CardCircleId
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await
import java.util.Date
import javax.inject.Inject

internal data class AccessRequest(
    val id: String, val card: String, val circle: String, val owner: String, val member: String,
    val amount: Long, val reason: String, val returnDay: Long, val issued: Long, val status: String,
    val decision: Long?
) {
    fun canReveal(user: String, now: Long) = member == user && status == "approved" &&
        decision != null && now >= decision && now < AccessPolicy.grantUntilMs(decision)

    fun stateAt(now: Long): String = when {
        status == "pending" && now >= AccessPolicy.pendingUntilMs(issued, returnDay) -> "expired"
        status in listOf("approved", "released") && decision != null &&
            now >= AccessPolicy.grantUntilMs(decision) -> "expired"
        else -> status
    }
}

internal data class RequestTerms(val paise: Long, val reason: String, val day: Long) {
    fun valid(available: Long, now: Long) = paise in 1L..minOf(available, 10_000_000L) &&
        AccessPolicy.reason(reason) == reason && AccessPolicy.validReturnDay(day, now)
}

internal class AccessRepository @Inject constructor(private val db: FirebaseFirestore) {
    private val requests get() = db.collection("accessRequests")

    private fun observe(field: String, code: String) = callbackFlow<List<AccessRequest>?> {
        val listener = requests.whereEqualTo(field, code)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) close(error)
                else if (snapshot == null || snapshot.metadata.isFromCache) trySend(null)
                else if (!snapshot.metadata.hasPendingWrites()) try {
                    trySend(snapshot.documents.map { doc ->
                        fun text(key: String) = checkNotNull(doc.getString(key))
                        fun millis(key: String) = checkNotNull(doc.getTimestamp(key)).toDate().time
                        AccessRequest(doc.id, text("cardId"), text("circleId"), text("ownerCode"),
                            text("memberCode"), checkNotNull(doc.getLong("amountPaise")), text("reason"),
                            AccessPolicy.indiaDay(millis("returnAt")), millis("issuedAt"), text("status"),
                            doc.getTimestamp("decidedAt")?.toDate()?.time)
                    })
                } catch (invalid: Exception) { close(invalid) }
            }
        awaitClose { listener.remove() }
    }

    fun history(user: CardCircleId) = combine(observe("memberCode", user.value),
        observe("ownerCode", user.value)) { sent, received ->
        if (sent == null || received == null) null else (sent + received).sortedByDescending { it.issued }
    }

    // Never put the returned fields in the history stream or a retained UI state.
    fun details(user: CardCircleId, item: AccessRequest): Flow<GeneratedDemo> = callbackFlow {
        check(db.firestoreSettings.cacheSettings is MemoryCacheSettings)
        check(item.canReveal(user.value, System.currentTimeMillis()))
        val head = db.collection("accessHeads").document(item.card + "_" + user.value)
            .get(Source.SERVER).await()
        check(!head.metadata.isFromCache && !head.metadata.hasPendingWrites() &&
            head.getString("requestId") == item.id)
        val preview = db.collection("circles").document(item.circle)
            .collection("cardPreviews").document(item.card).get(Source.SERVER).await()
        check(!preview.metadata.isFromCache && !preview.metadata.hasPendingWrites() &&
            preview.getString("ownerCode") == item.owner)
        val ending = checkNotNull(preview.getString("ending"))
        var verified = false
        val listener = db.collection("demoDetails").document(item.card)
            .addSnapshotListener(MetadataChanges.INCLUDE) { doc, error ->
                if (error != null) close(error)
                else if (doc != null && doc.metadata.isFromCache && !verified) return@addSnapshotListener
                else if (doc == null || !doc.exists() || doc.metadata.hasPendingWrites() ||
                    !item.canReveal(user.value, System.currentTimeMillis())) close(IllegalStateException())
                else if (doc.metadata.isFromCache) {
                    if (verified) close(IllegalStateException())
                } else try {
                    verified = true
                    trySend(GeneratedDemo.validated(ending, checkNotNull(doc.getString("demoId")),
                        checkNotNull(doc.getString("demoExpiry")), checkNotNull(doc.getString("demoCode"))))
                } catch (invalid: Exception) { close(invalid) }
            }
        awaitClose { listener.remove() }
    }

    suspend fun send(user: CardCircleId, owner: String, circle: String, card: String, terms: RequestTerms) {
        val ref = requests.document()
        val group = db.collection("circles").document(circle)
        val head = db.collection("accessHeads").document(card + "_" + user.value)
        db.runTransaction { tx ->
            val name = checkNotNull(tx.get(group).getString("name"))
            val preview = tx.get(group.collection("cardPreviews").document(card))
            check(preview.getString("ownerCode") == owner && user.value != owner)
            check(terms.valid(checkNotNull(preview.getLong("availablePaise")), System.currentTimeMillis()))
            tx.set(ref, mapOf("memberCode" to user.value, "ownerCode" to owner, "circleId" to circle,
                "cardId" to card, "amountPaise" to terms.paise, "reason" to terms.reason,
                "returnAt" to Timestamp(Date(AccessPolicy.indiaMidnight(terms.day))),
                "issuedAt" to FieldValue.serverTimestamp(), "status" to "pending"))
            tx.set(head, mapOf("requestId" to ref.id))
            tx.accessNotice(db, ref.id, "pending", owner, user.value, circle, card, name)
            true
        }.await()
    }
}

internal fun Transaction.accessNotice(db: FirebaseFirestore, id: String, status: String,
    recipient: String, actor: String, circle: String, card: String, name: String) {
    val kind = "access_" + status
    val ref = db.collection("notifications").document(recipient).collection("items").document(id + "_" + kind)
    set(ref, mapOf("kind" to kind, "requestId" to id, "actorCode" to actor, "name" to name,
        "circleId" to circle, "cardId" to card, "createdAt" to FieldValue.serverTimestamp()))
}

