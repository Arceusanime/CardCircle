package com.slabs.cardcircle.feature.identity

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreException.Code
import com.slabs.cardcircle.core.error.AppError
import com.slabs.cardcircle.core.ui.UiState
import com.slabs.cardcircle.feature.auth.hasGoogleSession
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object IdentityModule {
    @Provides @Singleton
    fun firestore(): FirebaseFirestore = FirebaseFirestore.getInstance()

    @Provides @Singleton
    fun identityRepository(auth: FirebaseAuth, database: FirebaseFirestore): IdentityRepository =
        FirestoreIdentityRepository(auth, database)
}

internal class FirestoreIdentityRepository(
    private val auth: FirebaseAuth,
    private val database: FirebaseFirestore
) : IdentityRepository {
    private fun currentUid() = auth.currentUser?.takeIf { user ->
        hasGoogleSession(user.isAnonymous, user.providerData.map { it.providerId })
    }?.uid

    override val accounts = callbackFlow<String?> {
        val listener = FirebaseAuth.AuthStateListener { trySend(currentUid()) }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    override suspend fun resolve(uid: String): UiState<CardCircleId> {
        val account = database.collection("accountIds").document(uid)
        return resolveIdentity { candidate ->
            if (currentUid() != uid) return@resolveIdentity UiState.Failure(AppError.ACCESS_DENIED)
            try {
                val code = database.runTransaction { transaction ->
                    val existing = transaction.get(account)
                    if (existing.exists()) {
                        existing.data?.get("code") as? String
                    } else {
                        val reservation = database.collection("reservedIds").document(candidate.value)
                        transaction.set(account, mapOf("code" to candidate.value))
                        transaction.set(reservation, mapOf("uid" to uid))
                        candidate.value
                    }
                }.await()
                when {
                    currentUid() != uid -> UiState.Failure(AppError.ACCESS_DENIED)
                    code == null -> UiState.Failure(AppError.UNEXPECTED)
                    else -> UiState.Content(CardCircleId(code))
                }
            } catch (error: FirebaseFirestoreException) {
                UiState.Failure(when (error.code) {
                    Code.PERMISSION_DENIED, Code.ALREADY_EXISTS -> AppError.ACCESS_DENIED
                    Code.UNAVAILABLE, Code.DEADLINE_EXCEEDED -> AppError.NETWORK_UNAVAILABLE
                    else -> AppError.UNEXPECTED
                })
            } catch (_: IllegalArgumentException) {
                UiState.Failure(AppError.UNEXPECTED)
            }
        }
    }
}
