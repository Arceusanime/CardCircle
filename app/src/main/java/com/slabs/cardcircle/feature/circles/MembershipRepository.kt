package com.slabs.cardcircle.feature.circles

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.slabs.cardcircle.feature.identity.CardCircleId
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

internal data class Membership(val circle: String, val creator: String, val member: String)
internal data class JoinedCircle(val id: String, val name: String, val creator: String)
internal data class Memberships(
    val rosters: Map<String, List<String>>,
    val joined: List<JoinedCircle>
)

internal fun List<Membership>.rostersFor(code: String) =
    filter { it.creator == code }.groupBy({ it.circle }, { it.member })

internal fun List<Membership>.joinedBy(code: String) =
    filter { it.member == code && it.creator != code }

internal class MembershipRepository @Inject constructor(private val db: FirebaseFirestore) {
    private fun active(field: String, code: String): Flow<List<Membership>?> = callbackFlow {
        val listener = db.collection("circleMembers")
            .whereEqualTo(field, code).whereEqualTo("status", "active")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                when {
                    error != null -> close(error)
                    snapshot == null || snapshot.metadata.isFromCache -> trySend(null)
                    !snapshot.metadata.hasPendingWrites() -> trySend(snapshot.documents.map { doc ->
                        Membership(doc.getString("circleId").orEmpty(),
                            doc.getString("creatorCode").orEmpty(), doc.getString("memberCode").orEmpty())
                    })
                }
            }
        awaitClose { listener.remove() }
    }

    fun observe(user: CardCircleId): Flow<Memberships?> {
        val code = user.value
        val joined = active("memberCode", code).map { rows ->
            rows?.joinedBy(code)?.mapNotNull { membership ->
                // An archived circle keeps historical memberships but denies member reads.
                try {
                    val circle = db.collection("circles").document(membership.circle).get(Source.SERVER).await()
                    if (circle.getString("status") == "active" && circle.getString("creatorCode") == membership.creator)
                        JoinedCircle(circle.id, requireNotNull(circle.getString("name")), membership.creator)
                    else null
                } catch (e: FirebaseFirestoreException) {
                    if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw e
                    null
                }
            }
        }
        return combine(active("creatorCode", code), joined) { owned, others ->
            if (owned == null || others == null) null else Memberships(owned.rostersFor(code), others)
        }
    }
}
