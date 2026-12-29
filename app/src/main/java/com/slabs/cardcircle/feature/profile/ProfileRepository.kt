package com.slabs.cardcircle.feature.profile

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import com.google.firebase.firestore.MetadataChanges

internal data class Profile(
    val fullName: String?,
    val email: String?,
    val photo: String?,
    val createdAt: Long?,
    val displayName: String?
)

private val unsafe = Regex("[\\p{C}\\p{Zl}\\p{Zp}]")

internal fun validDisplayName(name: String) = name.isNotBlank() && !unsafe.containsMatchIn(name)

internal fun sharedName(saved: String?, google: String?) =
    saved?.takeIf(::validDisplayName) ?: google?.trim()?.takeIf(::validDisplayName)

internal class ProfileRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val database: FirebaseFirestore
) {
    private fun account(uid: String) = checkNotNull(auth.currentUser?.takeIf {
        it.uid == uid && !it.isAnonymous
    })

    suspend fun read(uid: String): Profile {
        account(uid)
        val snapshot = database.collection("users").document(uid).get(Source.SERVER).await()
        val user = account(uid)
        val google = user.providerData.first { it.providerId == GoogleAuthProvider.PROVIDER_ID }
        val photo = google.photoUrl?.takeIf {
            it.scheme == "https" && it.host?.endsWith(".googleusercontent.com") == true
        }
        return Profile(google.displayName, google.email, photo?.toString(),
            user.metadata?.creationTimestamp?.takeIf { it > 0 },
            snapshot.getString("displayName")?.takeIf(::validDisplayName))
    }

    suspend fun sync(uid: String, code: String) {
        val google = account(uid).providerData.firstOrNull { it.providerId == GoogleAuthProvider.PROVIDER_ID }
        val personal = database.collection("users").document(uid)
        val shared = database.collection("displayNames").document(code)
        database.runTransaction { tx ->
            account(uid)
            val saved = tx.get(personal).getString("displayName")
            val name = sharedName(saved, google?.displayName) ?: return@runTransaction false
            val existing = tx.get(shared).getString("displayName")
            val fields = mapOf("displayName" to name)
            if (saved != name) tx.set(personal, fields)
            if (existing != name) tx.set(shared, fields)
            true
        }.await()
    }

    fun observeName(uid: String, circle: String, target: String) = callbackFlow<String?> {
        account(uid)
        val scope = database.collection("accountIds").document(uid).collection("nameScopes").document(target)
        database.runTransaction { tx ->
            account(uid)
            if (tx.get(scope).getString("circle") != circle) tx.set(scope, mapOf("circle" to circle))
            true
        }.await()
        account(uid)
        val listener = database.collection("displayNames").document(target)
            .addSnapshotListener(MetadataChanges.INCLUDE) { doc, error ->
                val safe = doc?.takeIf { error == null && auth.currentUser?.uid == uid &&
                    !it.metadata.isFromCache && !it.metadata.hasPendingWrites() }
                trySend(safe?.getString("displayName")?.takeIf(::validDisplayName))
            }
        awaitClose { listener.remove() }
    }

    suspend fun save(uid: String, name: String) {
        require(validDisplayName(name))
        val ref = database.collection("users").document(uid)
        database.runTransaction { transaction ->
            account(uid)
            val code = checkNotNull(transaction.get(database.collection("accountIds").document(uid)).getString("code"))
            val fields = mapOf("displayName" to name)
            transaction.set(ref, fields)
            transaction.set(database.collection("displayNames").document(code), fields)
            true
        }.await()
        account(uid)
    }
}
