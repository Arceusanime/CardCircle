package com.slabs.cardcircle.feature.wallet

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MemoryCacheSettings
import com.google.firebase.firestore.MetadataChanges
import com.slabs.cardcircle.feature.identity.CardCircleId
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

internal class WalletRepository @Inject constructor(
    private val db: FirebaseFirestore, private val auth: FirebaseAuth, private val sharing: SharingRepository
) {
    fun observe(owner: CardCircleId): Flow<List<WalletCard>?> = callbackFlow {
        val registration = db.collection("walletCards")
            .whereEqualTo("ownerCode", owner.value)
            .whereIn("status", listOf("active", "frozen"))
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                when {
                    error != null -> close(error)
                    snapshot == null || snapshot.metadata.isFromCache -> trySend(null)
                    !snapshot.metadata.hasPendingWrites() -> try {
                        trySend(snapshot.documents.sortedByDescending { it.getTimestamp("createdAt") }.map { doc ->
                            WalletCard(doc.id, requireNotNull(doc.getString("nickname")),
                                Finish.entries.first { it.key == doc.getString("finish") },
                                requireNotNull(doc.getString("ending")), doc.getString("status") == "frozen", doc.getLong("limitPaise"),
                                doc.getLong("reservedPaise") ?: 0L)
                        })
                    } catch (invalid: RuntimeException) {
                        close(invalid)
                    }
                }
            }
        awaitClose { registration.remove() }
    }

    suspend fun update(owner: CardCircleId, card: WalletCard, change: CardChange): Boolean {
        val uid = checkNotNull(auth.currentUser).uid
        val ref = db.collection("walletCards").document(card.id)
        val patch = card.patch(change)
        val targets = if (change is CardChange.Edit) sharing.editTargets(owner) else emptyList()
        return db.runTransaction { tx ->
            val latest = tx.get(ref)
            check(auth.currentUser?.uid == uid && latest.getString("ownerCode") == owner.value)
            if (latest.getString("status") != (if (card.frozen) "frozen" else "active") ||
                latest.getString("nickname") != card.nickname ||
                latest.getLong("limitPaise") != card.limitPaise ||
                (latest.getLong("reservedPaise") ?: 0L) != card.reservedPaise ||
                latest.getString("finish") != card.finish.key ||
                latest.getString("ending") != card.ending) return@runTransaction false
            val linked = targets.filter { tx.get(it.collection("cardLinks").document(card.id)).exists() }
            val fields = if (patch["status"] == "frozen") {
                patch + ("frozenAt" to FieldValue.serverTimestamp())
            } else patch
            tx.update(ref, fields)
            if (change is CardChange.Edit) {
                val updated = card.copy(nickname = change.draft.nickname.trim(),
                    finish = change.draft.finish, limitPaise = change.draft.limitPaise)
                linked.forEach {
                    tx.set(it.collection("cardPreviews").document(card.id), updated.preview(owner).fields())
                }
            }
            true
        }.await()
    }

    // Both checks read the slot documents in the transaction, including empty ones.
    // A concurrent circle creation or link invalidates the final snapshot.
    suspend fun archive(owner: CardCircleId, card: WalletCard, verify: suspend () -> Boolean): ArchiveResult {
        val uid = checkNotNull(auth.currentUser).uid
        val account = db.collection("accountIds").document(uid)
        val ref = db.collection("walletCards").document(card.id)
        suspend fun checkAndWrite(commit: Boolean) = db.runTransaction { tx ->
            check(auth.currentUser?.uid == uid && tx.get(account).getString("code") == owner.value)
            val current = tx.get(ref)
            if (current.getString("ownerCode") != owner.value ||
                current.getString("status") != (if (card.frozen) "frozen" else "active") ||
                current.getString("nickname") != card.nickname || current.getString("ending") != card.ending ||
                current.getString("finish") != card.finish.key) return@runTransaction ArchiveResult.Changed
            val slot = account.collection("cardSlots").document(checkNotNull(current.getString("slot")))
            if (tx.get(slot).getString("cardId") != card.id) return@runTransaction ArchiveResult.Changed
            for (n in 1..5) {
                val group = tx.get(account.collection("circleSlots").document(n.toString()))
                    .getString("circleId") ?: continue
                val edge = db.collection("circles").document(group).collection("cardLinks").document(card.id)
                if (tx.get(edge).exists()) return@runTransaction ArchiveResult.Linked
            }
            if (!commit) return@runTransaction ArchiveResult.Ready
            tx.update(ref, "status", "archived", "archivedAt", FieldValue.serverTimestamp())
            tx.delete(slot)
            ArchiveResult.Saved
        }.await()
        val result = checkAndWrite(false)
        if (result != ArchiveResult.Ready) return result
        if (!verify()) return ArchiveResult.Cancelled
        check(auth.currentUser?.uid == uid)
        return checkAndWrite(true)
    }

    suspend fun readDetails(card: WalletCard): GeneratedDemo {
        check(!card.frozen && db.firestoreSettings.cacheSettings is MemoryCacheSettings)
        val uid = checkNotNull(auth.currentUser).uid
        val doc = db.collection("demoDetails").document(card.id)
            .get(com.google.firebase.firestore.Source.SERVER).await()
        check(auth.currentUser?.uid == uid && !doc.metadata.isFromCache && !doc.metadata.hasPendingWrites())
        return GeneratedDemo.validated(card.ending, requireNotNull(doc.getString("demoId")),
            requireNotNull(doc.getString("demoExpiry")), requireNotNull(doc.getString("demoCode")))
    }

    suspend fun create(owner: CardCircleId, draft: CardDraft): String? {
        check(db.firestoreSettings.cacheSettings is MemoryCacheSettings)
        val uid = checkNotNull(auth.currentUser).uid
        val account = db.collection("accountIds").document(uid)
        val slots = account.collection("cardSlots")
        val card = db.collection("walletCards").document()
        val restricted = db.collection("demoDetails").document(card.id)
        // Generate once per submission so a transaction retry uses the same values.
        val generated = GeneratedDemo.generate()
        return db.runTransaction<String?> { tx ->
            check(auth.currentUser?.uid == uid && tx.get(account).getString("code") == owner.value)
            val slot = freeCardSlot { tx.get(slots.document(it)).exists() }
                ?: return@runTransaction null
            tx.set(card, mapOf(
                "ownerCode" to owner.value, "nickname" to draft.nickname.trim(),
                "limitPaise" to draft.limitPaise, "finish" to draft.finish.key, "ending" to generated.ending, "slot" to slot,
                "status" to "active", "createdAt" to FieldValue.serverTimestamp()
            ))
            tx.set(slots.document(slot), mapOf("cardId" to card.id))
            tx.set(restricted, mapOf("demoId" to generated.demoId,
                "demoCode" to generated.demoCode, "demoExpiry" to generated.demoExpiry))
            card.id
        }.await()
    }
}
