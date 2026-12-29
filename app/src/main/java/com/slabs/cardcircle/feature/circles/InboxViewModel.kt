package com.slabs.cardcircle.feature.circles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import com.slabs.cardcircle.feature.identity.CardCircleId
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

internal enum class InboxFilter { All, Pending, Expired }
internal enum class InboxStatus { Loading, Ready, Waiting, Failed }
internal enum class DecisionResult { Joined, Declined, Unavailable, Failed }
internal data class InboxState(
    val owner: CardCircleId? = null,
    val status: InboxStatus = InboxStatus.Loading,
    val items: List<Invitation> = emptyList(),
    val now: Timestamp = Timestamp.now(),
    val busy: Invitation? = null,
    val result: DecisionResult? = null,
    val name: String = ""
) {
    val count get() = items.count { it.actionable(now) }
    fun filtered(filter: InboxFilter) = when (filter) {
        InboxFilter.All -> items
        InboxFilter.Pending -> items.filter { it.actionable(now) }
        InboxFilter.Expired -> items.filter { it.expired(now) }
    }
}

@HiltViewModel
internal class InboxViewModel @Inject constructor(
    private val repository: InboxRepository
) : ViewModel() {
    private val current = MutableStateFlow(InboxState())
    val state = current.asStateFlow()
    private var operation: Job? = null

    // Collected by the unlocked shell so the badge and panel share one listener.
    suspend fun observe(owner: CardCircleId) {
        if (current.value.owner != owner) {
            operation?.cancel()
            current.value = InboxState(owner)
        } else current.update { it.copy(status = InboxStatus.Loading, items = emptyList()) }
        try {
            repository.observe(owner).collectLatest { items ->
                if (items == null) {
                    current.update { it.copy(status = InboxStatus.Waiting, items = emptyList()) }
                    return@collectLatest
                }
                var now = Timestamp.now()
                current.update { it.copy(status = InboxStatus.Ready, items = items, now = now) }
                while (true) {
                    val next = items.filter { it.actionable(now) }.minOfOrNull { it.expiresAt } ?: break
                    delay((next.toDate().time - System.currentTimeMillis()).coerceIn(1L, 60000L))
                    now = Timestamp.now()
                    current.update { it.copy(now = now) }
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            current.update { it.copy(status = InboxStatus.Failed, items = emptyList()) }
        }
    }

    fun decide(item: Invitation, decision: Decision) {
        val snapshot = current.value
        if (snapshot.owner != item.recipient || snapshot.busy != null || item !in snapshot.items) return
        if (!item.actionable(Timestamp.now())) {
            current.update { it.copy(now = Timestamp.now()) }
            return
        }
        current.update { it.copy(busy = item, result = null, name = item.name) }
        operation = viewModelScope.launch {
            val result = try {
                repository.decide(item, decision)
                if (decision == Decision.Accept) DecisionResult.Joined else DecisionResult.Declined
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) DecisionResult.Unavailable
                else DecisionResult.Failed
            } catch (_: IllegalStateException) {
                DecisionResult.Unavailable
            } catch (_: Exception) {
                DecisionResult.Failed
            }
            current.update {
                val success = result == DecisionResult.Joined || result == DecisionResult.Declined
                it.copy(busy = null, result = result, items = if (success) it.items.map { row -> if (row == item) row.copy(status = decision.status) else row } else it.items)
            }
        }
    }

    fun dismiss() = current.update { it.copy(result = null, name = "") }
}
