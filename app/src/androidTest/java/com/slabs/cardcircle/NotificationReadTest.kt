package com.slabs.cardcircle

import androidx.test.platform.app.InstrumentationRegistry
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.junit.Assume.assumeTrue
import org.junit.Test

// Opt-in, read-only verification against the currently signed-in account.
class NotificationReadTest {
    @Test fun verifyLatestRevocation() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("revocationRead") == "true")
        runBlocking {
            withTimeout(30000L) {
                val db = FirebaseFirestore.getInstance()
                suspend fun read(path: String) = db.document(path).get(Source.SERVER).await()
                val uid = checkNotNull(FirebaseAuth.getInstance().currentUser).uid
                val code = checkNotNull(read("accountIds/$uid").getString("code"))
                suspend fun history(key: String) = db.collection("accessRequests")
                    .whereEqualTo(key, code).get(Source.SERVER).await().documents
                val received = history("ownerCode")
                val item = checkNotNull((received + history("memberCode"))
                    .filter { it.getString("status") == "revoked" }
                    .maxByOrNull { checkNotNull(it.getTimestamp("revokedAt")) })
                check(item.getBoolean("held") == false)
                check(checkNotNull(item.getTimestamp("decidedAt")) <= checkNotNull(item.getTimestamp("revokedAt")))
                val card = checkNotNull(item.getString("cardId"))
                val circle = checkNotNull(item.getString("circleId"))
                val available = checkNotNull(read("circles/$circle/cardPreviews/$card").getLong("availablePaise"))
                check(available >= 0)
                val result = if (item.getString("ownerCode") == code) {
                    val wallet = read("walletCards/$card")
                    val remaining = received.filter { it.getString("cardId") == card && it.getBoolean("held") == true }
                        .sumOf { checkNotNull(it.getLong("amountPaise")) }
                    check(wallet.getLong("reservedPaise") == remaining)
                    check(checkNotNull(wallet.getLong("limitPaise")) - remaining == available)
                    "Owner ledger verified. Other holds present: " + (remaining > 0)
                } else {
                    for (kind in listOf("access_approved", "access_revoked")) {
                        val event = read("notifications/$code/items/" + item.id + "_" + kind)
                        check(event.getString("requestId") == item.id && event.getString("kind") == kind)
                    }
                    check(read("accessHeads/" + card + "_" + code).getString("requestId") == item.id)
                    "Member history and both events verified"
                }
                InstrumentationRegistry.getInstrumentation().sendStatus(0, android.os.Bundle().apply {
                    putString("stream", result)
                })
            }
        }
    }


    // Explicitly opt in after a live approval. Never read restricted card details.
    @Test fun verifyLatestApproval() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("approvalRead") == "true")
        runBlocking {
            withTimeout(30000L) {
                val db = FirebaseFirestore.getInstance()
                suspend fun read(path: String) = db.document(path).get(Source.SERVER).await()
                val uid = checkNotNull(FirebaseAuth.getInstance().currentUser).uid
                val code = checkNotNull(read("accountIds/$uid").getString("code"))
                val sent = InstrumentationRegistry.getArguments().getString("memberRead") == "true"
                val requests = db.collection("accessRequests")
                    .whereEqualTo(if (sent) "memberCode" else "ownerCode", code)
                    .whereEqualTo("held", true).get(Source.SERVER).await().documents
                val item = checkNotNull(requests.maxByOrNull { checkNotNull(it.getTimestamp("decidedAt")) })
                check(item.getString("status") == "approved")
                val approval = checkNotNull(item.getTimestamp("decidedAt")).toDate().time
                check(System.currentTimeMillis() - approval in 0L until 86400000L)
                val card = checkNotNull(item.getString("cardId"))
                val circle = checkNotNull(item.getString("circleId"))
                val kind = if (sent) "access_approved" else "access_pending"
                val event = read("notifications/$code/items/" + item.id + "_" + kind)
                check(event.getString("requestId") == item.id && event.getString("kind") == kind)
                val preview = read("circles/$circle/cardPreviews/$card")
                val available = checkNotNull(preview.getLong("availablePaise"))
                check(available >= 0)
                if (sent) {
                    check(read("accessHeads/" + card + "_" + code).getString("requestId") == item.id)
                } else {
                    val wallet = read("walletCards/$card")
                    val total = requests.filter { it.getString("cardId") == card }
                        .sumOf { checkNotNull(it.getLong("amountPaise")) }
                    check(total > 0 && wallet.getLong("reservedPaise") == total)
                    check(checkNotNull(wallet.getLong("limitPaise")) - total == available)
                }
            }
        }
    }


    @Test fun verifyFeedAndCheckForAutomaticWrites() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("notificationRead") == "true")
        runBlocking {
            withTimeout(30000L) {
                val db = FirebaseFirestore.getInstance()
                val uid = checkNotNull(FirebaseAuth.getInstance().currentUser).uid
                suspend fun field(path: String, key: String) =
                    db.document(path).get(Source.SERVER).await().getString(key)
                val code = checkNotNull(field("accountIds/$uid", "code"))
                db.collection("notifications/$code/items")
                    .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
                    .get(Source.SERVER).await()
                val profile = checkNotNull(field("users/$uid", "displayName"))
                check(field("displayNames/$code", "displayName") == profile) { "Profile sync would write" }
                val requests = db.collection("accessRequests")
                requests.whereEqualTo("memberCode", code).get(Source.SERVER).await()
                requests.whereEqualTo("ownerCode", code).get(Source.SERVER).await()
                check(requests.whereEqualTo("ownerCode", code).whereEqualTo("held", true)
                    .get(Source.SERVER).await().isEmpty) { "Reservation cleanup possible" }
                val invitations = db.collection("circleInvites").whereEqualTo("recipientCode", code)
                    .get(Source.SERVER).await()
                check(invitations.documents.none {
                    it.getString("status") == "pending" &&
                        checkNotNull(it.getTimestamp("issuedAt")).toDate().time + 604800000L <=
                        System.currentTimeMillis() + 600000L
                }) { "Automatic expiry processing possible" }
            }
        }
    }
}
