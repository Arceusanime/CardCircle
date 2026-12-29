package com.slabs.cardcircle.feature.notifications

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.*
import com.slabs.cardcircle.feature.circles.Invitation
import com.slabs.cardcircle.feature.identity.CardCircleId
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

internal data class Notice(val id: String, val kind: String, val circle: String,
    val name: String, val actor: String, val time: Timestamp, val unread: Boolean)

private fun FirebaseFirestore.items(code: String) =
    collection("notifications").document(code).collection("items")

internal fun Transaction.notifyRecipient(db: FirebaseFirestore, recipient: String, actor: String,
    circle: String, name: String, kind: String, card: String = "") {
    set(db.items(recipient).document(), mapOf("kind" to kind, "circleId" to circle,
        "name" to name, "actorCode" to actor, "cardId" to card, "createdAt" to FieldValue.serverTimestamp()))
}

internal class NoticeRepository @Inject constructor(
    private val db: FirebaseFirestore, private val auth: FirebaseAuth
) {
    fun observe(owner: CardCircleId) = callbackFlow<List<Notice>?> {
        val uid = checkNotNull(auth.currentUser).uid
        val registration = db.items(owner.value).orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                when {
                    error != null -> close(error)
                    auth.currentUser?.uid != uid || snapshot == null || snapshot.metadata.isFromCache -> trySend(null)
                    !snapshot.metadata.hasPendingWrites() -> try {
                        trySend(snapshot.documents.map { doc ->
                            Notice(doc.id, checkNotNull(doc.getString("kind")), checkNotNull(doc.getString("circleId")),
                                checkNotNull(doc.getString("name")), checkNotNull(doc.getString("actorCode")),
                                checkNotNull(doc.getTimestamp("createdAt")), !doc.contains("readAt"))
                        })
                    } catch (invalid: RuntimeException) { close(invalid) }
                }
            }
        awaitClose { registration.remove() }
    }

    suspend fun mark(owner: CardCircleId, unread: List<Notice>) {
        val items = db.items(owner.value)
        unread.filter { it.unread }.chunked(400).forEach { chunk ->
            db.runBatch { batch ->
                chunk.forEach { batch.update(items.document(it.id), "readAt", FieldValue.serverTimestamp()) }
            }.await()
        }
    }

    suspend fun recordExpiry(item: Invitation) {
        val ref = db.items(item.recipient.value).document(item.circleId + "_" + item.issuedAt.toDate().time)
        db.runTransaction { tx ->
            if (!tx.get(ref).exists()) {
                val source = tx.get(db.collection("circleInvites").document(item.key))
                if (source.getString("status") == "pending" && source.getTimestamp("issuedAt") == item.issuedAt) {
                    tx.set(ref, mapOf("kind" to "expired", "circleId" to item.circleId,
                        "name" to item.name, "actorCode" to item.creator, "cardId" to "", "createdAt" to item.expiresAt))
                }
            }
            true
        }.await()
    }
}
