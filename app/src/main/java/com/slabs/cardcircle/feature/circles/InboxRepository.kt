package com.slabs.cardcircle.feature.circles

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.slabs.cardcircle.feature.identity.CardCircleId
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import com.slabs.cardcircle.feature.notifications.notifyRecipient

internal data class Invitation(
    val circleId: String,
    val name: String,
    val creator: String,
    val recipient: CardCircleId,
    val issuedAt: Timestamp, val status: String = "pending"
) {
    val key get() = circleId + "_" + recipient.value
    val expiresAt get() = Timestamp(issuedAt.seconds + 7L * 86400, issuedAt.nanoseconds)
    fun expired(now: Timestamp) = status == "pending" && now >= expiresAt
    fun actionable(now: Timestamp) = status == "pending" && now < expiresAt
}

internal enum class Decision(val status: String) { Accept("accepted"), Decline("declined") }

internal class InboxRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore
) {
    // A null snapshot indicates the server has not confirmed the local view.
    fun observe(code: CardCircleId): Flow<List<Invitation>?> = callbackFlow {
        val registration = db.collection("circleInvites")
            .whereEqualTo("recipientCode", code.value)

            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    close(error)
                } else if (snapshot == null || snapshot.metadata.isFromCache) {
                    trySend(null)
                } else if (!snapshot.metadata.hasPendingWrites()) {
                    try {
                        trySend(snapshot.documents.map { doc ->
                            Invitation(
                                requireNotNull(doc.getString("circleId")),
                                requireNotNull(doc.getString("name")),
                                requireNotNull(doc.getString("creatorCode")),
                                code, requireNotNull(doc.getTimestamp("issuedAt")),
                                requireNotNull(doc.getString("status"))
                            ).also { check(it.key == doc.id) }
                        }.sortedByDescending { it.issuedAt })
                    } catch (invalid: IllegalArgumentException) {
                        close(invalid)
                    } catch (invalid: IllegalStateException) {
                        close(invalid)
                    }
                }
            }
        awaitClose { registration.remove() }
    }

    suspend fun decide(item: Invitation, decision: Decision) {
        val uid = checkNotNull(auth.currentUser).uid
        val code = item.recipient.value
        val invitation = db.collection("circleInvites").document(item.key)
        db.runTransaction { tx ->
            check(auth.currentUser?.uid == uid)
            val latest = tx.get(invitation)
            check(latest.getTimestamp("issuedAt") == item.issuedAt &&
                latest.getString("status") == "pending" && latest.getString("recipientCode") == code)
            tx.notifyRecipient(db, item.creator, code, item.circleId, item.name, decision.status)
            tx.update(invitation, mapOf(
                "status" to decision.status, "decisionFor" to item.issuedAt,
                "decidedAt" to FieldValue.serverTimestamp()
            ))
            if (decision == Decision.Accept) {
                tx.set(db.collection("circleMembers").document(item.key), mapOf(
                    "circleId" to item.circleId, "memberCode" to code,
                    "creatorCode" to item.creator, "status" to "active",
                    "joinedAt" to FieldValue.serverTimestamp()
                ))
                // Never read the private roster. Patch only the caller's seat.
                tx.update(db.collection("circleCapacity").document(item.circleId),
                    FieldPath.of("changedCode"), code, FieldPath.of("seats", code), true)
            }
            true
        }.await()
    }
}
