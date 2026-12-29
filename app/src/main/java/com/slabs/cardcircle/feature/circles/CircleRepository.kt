package com.slabs.cardcircle.feature.circles

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.slabs.cardcircle.feature.identity.CardCircleId
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import com.slabs.cardcircle.feature.notifications.notifyRecipient

internal data class CircleDraft(val name: String, val description: String, val iconKey: String) {
    init {
        require(name.isNotBlank() && name.none { it.isISOControl() })
        require(iconKey.matches(Regex("[a-z][a-z0-9_]*")))
    }
}

internal fun circleNameKey(name: String) = name.trim().lowercase()

internal class DuplicateCircleName : IllegalArgumentException()

internal fun availableSlot(occupied: (String) -> Boolean): String? =
    (1..5).map { it.toString() }.firstOrNull { !occupied(it) }

internal data class OwnedCircle(val id: String, val name: String, val iconKey: String)

internal fun inviteRecipient(input: String, owner: CardCircleId): CardCircleId? =
    try {
        CardCircleId(input.trim()).takeUnless { it == owner }
    } catch (_: IllegalArgumentException) {
        null
    }

internal class CircleRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val db: FirebaseFirestore
) {
    suspend fun activeCircles(owner: CardCircleId): List<OwnedCircle> =
        db.collection("circles")
            .whereEqualTo("creatorCode", owner.value)
            .whereEqualTo("status", "active")
            .get(Source.SERVER).await().documents
            .sortedByDescending { it.getTimestamp("createdAt") }
            .map { OwnedCircle(it.id, requireNotNull(it.getString("name")), requireNotNull(it.getString("iconKey"))) }

    suspend fun details(id: String): CircleDetails {
        val snapshot = db.collection("circles").document(id).get(Source.SERVER).await()
        check(snapshot.getString("status") == "active")
        return CircleDetails(id, requireNotNull(snapshot.getString("creatorCode")),
            requireNotNull(snapshot.getString("slot")), CircleDraft(
                requireNotNull(snapshot.getString("name")), snapshot.getString("description").orEmpty(),
                requireNotNull(snapshot.getString("iconKey"))))
    }

    suspend fun edit(original: CircleDetails, draft: CircleDraft) {
        val uid = checkNotNull(auth.currentUser).uid
        val target = db.collection("circles").document(original.id)
        val account = db.collection("accountIds").document(uid)
        db.runTransaction { tx ->
            check(auth.currentUser?.uid == uid && tx.get(account).getString("code") == original.creator)
            val latest = tx.get(target)
            check(latest.getString("status") == "active" &&
                latest.getString("name") == original.draft.name &&
                latest.getString("description").orEmpty() == original.draft.description &&
                latest.getString("iconKey") == original.draft.iconKey)
            if (draft.name != original.draft.name) {
                for (n in 1..5) {
                    if (n.toString() == original.slot) continue
                    val id = tx.get(account.collection("circleSlots").document(n.toString()))
                        .getString("circleId") ?: continue
                    val name = requireNotNull(tx.get(db.collection("circles").document(id)).getString("name"))
                    if (circleNameKey(name) == circleNameKey(draft.name)) throw DuplicateCircleName()
                }
            }
            tx.update(target, mapOf("name" to draft.name, "iconKey" to draft.iconKey,
                "description" to (draft.description.takeIf { it.isNotEmpty() } ?: FieldValue.delete())))
            true
        }.await()
    }

    suspend fun invite(owner: CardCircleId, circle: OwnedCircle, recipient: CardCircleId) {
        require(owner != recipient)
        val uid = checkNotNull(auth.currentUser).uid
        val target = db.collection("circleInvites").document(circle.id + "_" + recipient.value)
        db.runTransaction { tx ->
            check(auth.currentUser?.uid == uid)
            val current = tx.get(db.collection("circles").document(circle.id))
            check(current.getString("creatorCode") == owner.value && current.getString("status") == "active")
            tx.notifyRecipient(db, recipient.value, owner.value, circle.id, circle.name, "invited")
            // Rules check the private ID directory, available seats and pending status.
            tx.set(target, mapOf(
                "circleId" to circle.id, "creatorCode" to owner.value,
                "recipientCode" to recipient.value, "name" to circle.name,
                "iconKey" to circle.iconKey, "status" to "pending",
                "issuedAt" to FieldValue.serverTimestamp()
            ))
            true
        }.await()
    }

    // Null means all five active slots were occupied in the transaction snapshot.
    suspend fun create(owner: CardCircleId, draft: CircleDraft): String? {
        val uid = checkNotNull(auth.currentUser).uid
        val account = db.collection("accountIds").document(uid)
        val slots = account.collection("circleSlots")
        val circle = db.collection("circles").document()
        val membership = db.collection("circleMembers").document(circle.id + "_" + owner.value)
        val capacity = db.collection("circleCapacity").document(circle.id)
        return db.runTransaction<String?> { tx ->
            check(auth.currentUser?.uid == uid)
            check(tx.get(account).getString("code") == owner.value)
            // Reading all slots makes a simultaneous change invalidate this transaction.
            val occupied = (1..5).mapNotNull { number ->
                val slot = number.toString()
                val id = tx.get(slots.document(slot)).getString("circleId") ?: return@mapNotNull null
                val name = requireNotNull(tx.get(db.collection("circles").document(id)).getString("name"))
                if (circleNameKey(name) == circleNameKey(draft.name)) throw DuplicateCircleName()
                slot
            }
            val slot = availableSlot { it in occupied }
                ?: return@runTransaction null
            val data = mutableMapOf<String, Any>(
                "creatorCode" to owner.value, "slot" to slot, "status" to "active",
                "name" to draft.name.trim(), "iconKey" to draft.iconKey,
                "createdAt" to FieldValue.serverTimestamp()
            )
            draft.description.trim().takeIf { it.isNotEmpty() }?.let { data["description"] = it }
            tx.set(circle, data)
            tx.set(slots.document(slot), mapOf("circleId" to circle.id))
            tx.set(membership, mapOf(
                "circleId" to circle.id, "creatorCode" to owner.value, "memberCode" to owner.value,
                "status" to "active", "joinedAt" to FieldValue.serverTimestamp()
            ))
            tx.set(capacity, mapOf("seats" to emptyMap<String, Boolean>()))
            circle.id
        }.await()
    }
}
