package com.slabs.cardcircle.feature.wallet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import com.slabs.cardcircle.core.error.AppError
import com.slabs.cardcircle.core.ui.UiState
import com.slabs.cardcircle.feature.identity.CardCircleId
import com.slabs.cardcircle.feature.identity.IdentityRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.slabs.cardcircle.feature.access.ReservationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import javax.inject.Inject

internal enum class ArchiveResult { Ready, Saving, Saved, Linked, Changed, Cancelled, Failed }

internal enum class WalletWriteStatus { Ready, Saving, Saved, Limit, Denied, Failed, Conflict }

internal data class WalletState(
    val owner: CardCircleId? = null,
    val cards: UiState<List<WalletCard>> = UiState.Loading,
    val add: WalletWriteStatus = WalletWriteStatus.Ready
)

@HiltViewModel
internal class WalletViewModel @Inject constructor(
    private val reservations: ReservationRepository,
    private val repository: WalletRepository, private val sharing: SharingRepository, identity: IdentityRepository
) : ViewModel() {
    private val current = MutableStateFlow(WalletState())
    val state = current.asStateFlow()
    private var submission: Job? = null
    private val sync = Mutex()
    private val failedOwner = MutableStateFlow<CardCircleId?>(null)
    val reservationFailure = failedOwner.asStateFlow()

    suspend fun refreshReservations(owner: CardCircleId) = sync.withLock {
        val success = try {
            reservations.refresh(owner)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
        failedOwner.value = if (success) null else owner
    }

    init {
        viewModelScope.launch {
            identity.accounts.drop(1).collect {
                submission?.cancel()
                current.value = WalletState()
            }
        }
    }

    fun owned(owner: CardCircleId) = sharing.owned(owner)
    fun joined(owner: CardCircleId) = sharing.memberships(owner)
    fun links(id: String) = sharing.links(id)
    fun preview(id: String, key: String, creator: String) = sharing.preview(id, key, creator)

    suspend fun share(owner: CardCircleId, id: String, card: WalletCard, link: Boolean): WalletWriteStatus {
        if (current.value.owner != owner) return WalletWriteStatus.Denied
        return try {
            sharing.change(owner, id, card, link)
            WalletWriteStatus.Saved
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            WalletWriteStatus.Failed
        }
    }

    suspend fun update(card: WalletCard, change: CardChange): WalletWriteStatus {
        val owner = current.value.owner ?: return WalletWriteStatus.Denied
        return try {
            if (repository.update(owner, card, change)) WalletWriteStatus.Saved else WalletWriteStatus.Conflict
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) WalletWriteStatus.Denied else WalletWriteStatus.Failed
        } catch (_: Exception) {
            WalletWriteStatus.Failed
        }
    }

    suspend fun archive(card: WalletCard, verify: suspend () -> Boolean): ArchiveResult {
        val owner = current.value.owner ?: return ArchiveResult.Changed
        return try {
            repository.archive(owner, card, verify)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            ArchiveResult.Failed
        }
    }

    suspend fun reveal(card: WalletCard, verify: suspend () -> Boolean): GeneratedDemo? {
        val owner = current.value.owner ?: return null
        if (card.frozen || !verify()) return null
        check(current.value.owner == owner)
        return repository.readDetails(card).also { check(current.value.owner == owner) }
    }

    suspend fun observe(owner: CardCircleId) {
        if (current.value.owner != owner) {
            submission?.cancel()
            current.value = WalletState(owner)
        }
        else current.update { it.copy(cards = UiState.Loading) }
        try {
            repository.observe(owner).collect { cards ->
                if (current.value.owner == owner) current.update {
                    it.copy(cards = if (cards == null) UiState.Failure(AppError.NETWORK_UNAVAILABLE)
                        else UiState.Content(cards))
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            if (current.value.owner == owner) current.update {
                it.copy(cards = UiState.Failure(if (e is FirebaseFirestoreException &&
                    e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) AppError.ACCESS_DENIED
                    else AppError.UNEXPECTED))
            }
        }
    }

    fun reset() {
        current.update { if (it.add == WalletWriteStatus.Saving) it else it.copy(add = WalletWriteStatus.Ready) }
    }

    fun add(owner: CardCircleId, draft: CardDraft) {
        val snapshot = current.value
        if (snapshot.owner != owner || snapshot.cards !is UiState.Content ||
            snapshot.add == WalletWriteStatus.Saved || submission?.isActive == true) return
        current.update { it.copy(add = WalletWriteStatus.Saving) }
        submission = viewModelScope.launch {
            val result = try {
                if (repository.create(owner, draft) == null) WalletWriteStatus.Limit else WalletWriteStatus.Saved
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: FirebaseFirestoreException) {
                if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) WalletWriteStatus.Denied
                else WalletWriteStatus.Failed
            } catch (_: Exception) {
                WalletWriteStatus.Failed
            }
            if (current.value.owner == owner) current.update { it.copy(add = result) }
        }
    }
}
