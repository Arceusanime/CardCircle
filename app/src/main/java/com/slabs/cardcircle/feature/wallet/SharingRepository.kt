package com.slabs.cardcircle.feature.wallet

import com.google.firebase.firestore.*
import com.slabs.cardcircle.feature.circles.CircleRepository
import com.slabs.cardcircle.feature.circles.MembershipRepository
import com.slabs.cardcircle.feature.identity.CardCircleId
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import com.slabs.cardcircle.feature.notifications.notifyRecipient

internal data class MaskedPreview(val owner: CardCircleId, val nickname: String, val finish: Finish, val ending: String,
    val availablePaise: Long? = null) {
    init {
        require(validNickname(nickname) && ending.matches(Regex("[0-9]{4}")))
    }
    fun fields() = buildMap<String, Any> {
        putAll(mapOf("ownerCode" to owner.value, "nickname" to nickname,
        "finish" to finish.key, "ending" to ending))
        availablePaise?.let { put("availablePaise", it) }
    }
}

internal fun WalletCard.preview(owner: CardCircleId) = MaskedPreview(owner, nickname, finish, ending, availablePaise)

internal class SharingRepository @Inject constructor(
    private val db: FirebaseFirestore, private val memberships: MembershipRepository,
    private val circles: CircleRepository
) {
    fun memberships(owner: CardCircleId) = memberships.observe(owner)

    private fun circle(id: String) = db.collection("circles").document(id)

    fun owned(owner: CardCircleId): Flow<Map<String, String>?> = callbackFlow {
        val reg = db.collection("circles").whereEqualTo("creatorCode", owner.value)
            .whereEqualTo("status", "active").addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) close(err)
                else trySend(snap?.takeUnless { it.metadata.isFromCache || it.metadata.hasPendingWrites() }
                    ?.documents?.associate { it.id to it.getString("name").orEmpty() })
            }
        awaitClose { reg.remove() }
    }

    fun links(id: String): Flow<Set<String>?> = callbackFlow {
        val reg = circle(id).collection("cardLinks")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) close(err)
                else trySend(snap?.takeUnless { it.metadata.isFromCache || it.metadata.hasPendingWrites() }
                    ?.documents?.map { it.id }?.toSet())
            }
        awaitClose { reg.remove() }
    }

    fun preview(id: String, key: String, creator: String): Flow<MaskedPreview?> = callbackFlow {
        val reg = circle(id).collection("cardPreviews").document(key)
            .addSnapshotListener(MetadataChanges.INCLUDE) { doc, err ->
                val safe = doc?.takeIf { err == null && it.exists() && !it.metadata.isFromCache &&
                    !it.metadata.hasPendingWrites() && it.getString("ownerCode") == creator }
                trySend(safe?.let {
                    runCatching {
                        MaskedPreview(CardCircleId(creator), requireNotNull(it.getString("nickname")),
                            Finish.entries.first { f -> f.key == it.getString("finish") },
                            requireNotNull(it.getString("ending")), it.getLong("availablePaise"))
                    }.getOrNull()
                })
            }
        awaitClose { reg.remove() }
    }

    suspend fun change(owner: CardCircleId, id: String, card: WalletCard, link: Boolean) {
        val ref = circle(id)
        val edge = ref.collection("cardLinks").document(card.id)
        val masked = ref.collection("cardPreviews").document(card.id)
        db.runTransaction { tx ->
            val group = tx.get(ref)
            check(group.getString("creatorCode") == owner.value && group.getString("status") == "active")
            check(tx.get(edge).exists() != link)
            val seats = tx.get(db.collection("circleCapacity").document(id)).get("seats") as Map<*, *>
            val recipients = seats.keys.filterIsInstance<String>().filter { code ->
                tx.get(db.collection("circleMembers").document(id + "_" + code)).getString("status") == "active"
            }
            recipients.forEach { code ->
                tx.notifyRecipient(db, code, owner.value, id, checkNotNull(group.getString("name")),
                    if (link) "shared" else "unshared", card.id)
            }
            if (link) {
                check(!card.frozen)
                tx.set(edge, mapOf("linkedAt" to FieldValue.serverTimestamp()))
                tx.set(masked, card.preview(owner).fields())
            } else {
                tx.delete(edge)
                tx.delete(masked)
            }
            true
        }.await()
    }

    suspend fun editTargets(owner: CardCircleId) = circles.activeCircles(owner).map { circle(it.id) }
}
