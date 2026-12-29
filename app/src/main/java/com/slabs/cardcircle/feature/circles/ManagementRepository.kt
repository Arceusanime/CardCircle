package com.slabs.cardcircle.feature.circles

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import com.slabs.cardcircle.feature.notifications.notifyRecipient

internal data class Participant(val code: String, val status: String, val since: Timestamp)
internal data class Management(val people: List<Participant>, val pending: List<Invitation>)

internal sealed interface CircleChange {
    data class Cancel(val invite: Invitation) : CircleChange
    data class Revoke(val person: Participant) : CircleChange
    data class Remove(val person: Participant) : CircleChange
    data object Leave : CircleChange
    data object Archive : CircleChange
}

internal fun CircleChange.allowed(owner: Boolean, actor: String) = when (this) {
    is CircleChange.Leave -> !owner
    is CircleChange.Archive -> owner
    is CircleChange.Cancel -> owner && actor == invite.creator
    is CircleChange.Revoke -> owner && actor != person.code && person.status == "active"
    is CircleChange.Remove -> owner && actor != person.code && person.status in listOf("active", "revoked")
}

internal class ManagementRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    suspend fun load(circle: CircleDetails, actor: String): Management {
        val owner = actor == circle.creator
        val rows = if (owner) db.collection("circleMembers")
            .whereEqualTo("creatorCode", actor).whereEqualTo("circleId", circle.id)
            .get(Source.SERVER).await().documents
        else listOf(db.collection("circleMembers").document(circle.id + "_" + actor).get(Source.SERVER).await())
        val people = rows.filter { it.getString("status") in listOf("active", "revoked") }.map {
            Participant(requireNotNull(it.getString("memberCode")), requireNotNull(it.getString("status")),
                requireNotNull(it.getTimestamp("joinedAt")))
        }.sortedBy { it.since }
        check(people.any { it.code == actor && it.status == "active" })
        if (!owner) return Management(people, emptyList())
        val pending = db.collection("circleInvites").whereEqualTo("creatorCode", actor)
            .whereEqualTo("circleId", circle.id).whereEqualTo("status", "pending")
            .get(Source.SERVER).await().documents.map {
                Invitation(circle.id, circle.draft.name, actor,
                    com.slabs.cardcircle.feature.identity.CardCircleId(requireNotNull(it.getString("recipientCode"))),
                    requireNotNull(it.getTimestamp("issuedAt")))
            }.filterNot { it.expired(Timestamp.now()) }
        return Management(people, pending)
    }

    suspend fun apply(circle: CircleDetails, actor: String, data: Management, action: CircleChange) {
        require(action.allowed(actor == circle.creator, actor))
        val uid = checkNotNull(auth.currentUser).uid
        val account = db.collection("accountIds").document(uid)
        val id = circle.id
        db.runTransaction { tx ->
            check(auth.currentUser?.uid == uid && tx.get(account).getString("code") == actor)
            val ref = db.collection("circles").document(id)
            val latest = tx.get(ref)
            check(latest.getString("status") == "active" && latest.getString("creatorCode") == circle.creator
                && latest.getString("name") == circle.draft.name)
            when (action) {
                CircleChange.Archive -> {
                    tx.update(ref, "status", "archived", "archivedAt", FieldValue.serverTimestamp())
                    tx.delete(account.collection("circleSlots").document(circle.slot))
                }
                is CircleChange.Cancel -> {
                    val invite = action.invite
                    require(invite in data.pending && invite.circleId == id)
                    val target = db.collection("circleInvites").document(invite.key)
                    val original = tx.get(target)
                    check(original.getString("status") == "pending" &&
                        original.getTimestamp("issuedAt") == invite.issuedAt)
                    tx.notifyRecipient(db, invite.recipient.value, actor, id,
                        checkNotNull(original.getString("name")), "cancelled")
                    tx.update(target, "status", "cancelled", "decidedAt", FieldValue.serverTimestamp(),
                        "decisionFor", invite.issuedAt)
                }
                else -> {
                    val (person, status) = when (action) {
                        CircleChange.Leave -> data.people.single { it.code == actor } to "left"
                        is CircleChange.Remove -> action.person to "removed"
                        is CircleChange.Revoke -> action.person to "revoked"
                        else -> error("Invalid member action")
                    }
                    require(person in data.people)
                    val member = db.collection("circleMembers").document(id + "_" + person.code)
                    val original = tx.get(member)
                    check(original.getTimestamp("joinedAt") == person.since &&
                        original.getString("status") == person.status)
                    val recipient = if (action == CircleChange.Leave) circle.creator else person.code
                    tx.notifyRecipient(db, recipient, actor, id, circle.draft.name, status)
                    tx.update(member, "status", status, "changedAt", FieldValue.serverTimestamp())
                    if (status != "revoked") {
                        tx.update(db.collection("circleCapacity").document(id),
                            FieldPath.of("changedCode"), person.code,
                            FieldPath.of("seats", person.code), FieldValue.delete())
                    }
                }
            }
            true
        }.await()
    }
}
