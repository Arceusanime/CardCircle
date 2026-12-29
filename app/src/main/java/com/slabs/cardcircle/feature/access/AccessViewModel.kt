package com.slabs.cardcircle.feature.access

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.slabs.cardcircle.feature.identity.CardCircleId
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

internal enum class AccessResult { Saved, Cancelled, Failed }
internal enum class SendStatus { Idle, Sending, Sent, Failed }
internal data class AccessState(val user: CardCircleId? = null, val requests: List<AccessRequest>? = null,
    val failed: Boolean = false, val card: String? = null, val sendStatus: SendStatus = SendStatus.Idle)

@HiltViewModel
internal class AccessViewModel @Inject constructor(private val repository: AccessRepository,
    private val decisions: DecisionRepository) : ViewModel() {
    private val current = MutableStateFlow(AccessState())
    val state = current.asStateFlow()
    private var sending: Job? = null

    suspend fun observe(user: CardCircleId?) {
        if (current.value.user != user) {
            sending?.cancel()
            current.value = AccessState(user)
        }
        if (user == null) return
        current.update { it.copy(failed = false) }
        repository.history(user).catch { current.update { it.copy(failed = true, requests = null) } }
            .collect { items -> current.update { it.copy(requests = items) } }
    }

    suspend fun decide(user: CardCircleId, item: AccessRequest, action: AccessDecision,
        verify: suspend () -> Boolean): AccessResult {
        if (current.value.user != user || !action.allowed(item, user.value, System.currentTimeMillis())) return AccessResult.Failed
        return try {
            if (action == AccessDecision.Approve && !verify()) return AccessResult.Cancelled
            check(current.value.user == user)
            decisions.decide(user, item, action)
            AccessResult.Saved
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) { AccessResult.Failed }
    }

    fun details(user: CardCircleId, item: AccessRequest) = repository.details(user, item).also {
        check(current.value.user == user && current.value.requests?.contains(item) == true)
    }

    fun clear() {
        if (current.value.sendStatus != SendStatus.Sending)
            current.update { it.copy(card = null, sendStatus = SendStatus.Idle) }
    }

    fun submit(user: CardCircleId, owner: String, circle: String, card: String, terms: RequestTerms) {
        if (current.value.user != user || current.value.sendStatus == SendStatus.Sending) return
        current.update { it.copy(card = card, sendStatus = SendStatus.Sending) }
        sending = viewModelScope.launch {
            val status = try {
                repository.send(user, owner, circle, card, terms)
                SendStatus.Sent
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) { SendStatus.Failed }
            current.update { if (it.user == user) it.copy(sendStatus = status) else it }
        }
    }
}

