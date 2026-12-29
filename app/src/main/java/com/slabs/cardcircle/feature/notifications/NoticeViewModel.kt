package com.slabs.cardcircle.feature.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.slabs.cardcircle.feature.circles.Invitation
import com.slabs.cardcircle.feature.identity.CardCircleId
import com.slabs.cardcircle.navigation.Destination
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

internal data class Feed(
    val owner: CardCircleId? = null, val items: List<Notice> = emptyList(),
    val loading: Boolean = true, val failed: Boolean = false, val marking: Boolean = false,
    val markFailed: Boolean = false, val expiryFailed: Boolean = false
) {
    val unread get() = items.count { it.unread }
}

internal fun noticeDestination(kind: String) = when (kind) {
    "accepted", "declined", "left" -> Destination.Circles
    "shared", "unshared" -> Destination.Shared
    "removed", "revoked" -> Destination.Joined
    "expired" -> Destination.Expired
    else -> Destination.Requests
}

@HiltViewModel
internal class NoticeViewModel @Inject constructor(private val repository: NoticeRepository) : ViewModel() {
    private val current = MutableStateFlow(Feed())
    val state = current.asStateFlow()

    suspend fun observe(owner: CardCircleId) {
        current.value = Feed(owner)
        try {
            repository.observe(owner).collect { rows ->
                current.update { it.copy(items = rows.orEmpty(), loading = false, failed = rows == null) }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            current.value = Feed(owner, loading = false, failed = true)
        }
    }

    suspend fun expire(owner: CardCircleId, items: List<Invitation>) {
        var failed = false
        for (item in items) {
            if (item.recipient != owner) continue
            try {
                repository.recordExpiry(item)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) { failed = true }
        }
        current.update { if (it.owner == owner) it.copy(expiryFailed = failed) else it }
    }

    fun mark(owner: CardCircleId, item: Notice?) {
        val before = current.value
        if (before.owner != owner || before.marking) return
        val unread = before.items.filter { it.unread && (item == null || item.id == it.id) }
        if (unread.isEmpty()) return
        current.value = before.copy(marking = true, markFailed = false)
        viewModelScope.launch {
            val failed = try {
                repository.mark(owner, unread)
                false
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) { true }
            current.update { if (it.owner == owner) it.copy(marking = false, markFailed = failed) else it }
        }
    }
}
