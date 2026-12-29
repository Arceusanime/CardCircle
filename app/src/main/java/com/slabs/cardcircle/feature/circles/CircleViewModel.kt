package com.slabs.cardcircle.feature.circles

import com.slabs.cardcircle.core.ui.UiState
import com.slabs.cardcircle.core.error.AppError
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestoreException
import com.slabs.cardcircle.feature.identity.CardCircleId
import com.slabs.cardcircle.feature.identity.IdentityRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

internal enum class CreationStatus { Ready, Saving, Created, Full, Duplicate, Denied, Failed }
internal data class CreationState(
    val owner: CardCircleId? = null,
    val status: CreationStatus = CreationStatus.Ready,
    val createdName: String = ""
)

@HiltViewModel
internal class CircleViewModel @Inject constructor(
    identity: IdentityRepository,
    private val management: ManagementRepository,
    private val memberships: MembershipRepository,
    private val repository: CircleRepository
) : ViewModel() {
    private val current = MutableStateFlow(CreationState())
    val state = current.asStateFlow()
    private var job: Job? = null
    private val sheet = MutableStateFlow<DetailState?>(null)
    val details = sheet.asStateFlow()
    private var sheetJob: Job? = null
    private val revisions = MutableStateFlow(0)
    val revision = revisions.asStateFlow()

    fun openDetails(user: CardCircleId, id: String) {
        if (sheet.value?.saving == true) return
        sheetJob?.cancel()
        val initial = DetailState(user, id)
        sheet.value = initial
        sheetJob = viewModelScope.launch {
            try {
                val circle = repository.details(id)
                val people = management.load(circle, user.value)
                sheet.value = initial.copy(circle = circle, management = people)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                sheet.value = initial.copy(error = DetailIssue.Failed)
            }
        }
    }

    fun changeCircle(action: CircleChange) {
        val state = sheet.value ?: return
        val circle = state.circle ?: return
        val data = state.management ?: return
        if (state.saving || state.completed != null) return
        sheet.value = state.copy(saving = true, error = null, saved = false)
        sheetJob = viewModelScope.launch {
            try {
                management.apply(circle, state.user.value, data, action)
                revisions.value++
                sheet.value = state.copy(completed = action, error = null)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                sheet.value = state.copy(error = DetailIssue.Failed, saved = false)
            }
        }
    }

    fun dismissDetails() {
        if (sheet.value?.saving == true) return
        sheetJob?.cancel()
        sheet.value = null
    }

    fun saveDetails(draft: CircleDraft) {
        val state = sheet.value ?: return
        val circle = state.circle ?: return
        if (state.saving || circle.creator != state.user.value) return
        sheet.value = state.copy(saving = true, error = null, saved = false)
        sheetJob = viewModelScope.launch {
            try {
                repository.edit(circle, draft)
                revisions.value++
                sheet.value = state.copy(circle = circle.copy(draft = draft), error = null, saved = true)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: DuplicateCircleName) {
                sheet.value = state.copy(error = DetailIssue.Duplicate, saved = false)
            } catch (_: Exception) {
                sheet.value = state.copy(error = DetailIssue.Failed, saved = false)
            }
        }
    }

    private var sending: Job? = null
    private val invitation = MutableStateFlow<InviteState?>(null)
    val inviteState = invitation.asStateFlow()

    fun openInvite(owner: CardCircleId, circle: OwnedCircle, label: String) {
        if (sending?.isActive != true) invitation.value = InviteState(owner, circle, label)
    }

    fun closeInvite() {
        if (invitation.value?.status != InviteStatus.Sending) invitation.value = null
    }

    fun sendInvite(input: String) {
        val draft = invitation.value ?: return
        if (draft.status == InviteStatus.Sent || sending?.isActive == true) return
        val recipient = inviteRecipient(input, draft.owner) ?: return
        invitation.value = draft.copy(status = InviteStatus.Sending, recipient = recipient.value)
        sending = viewModelScope.launch {
            val status = try {
                repository.invite(draft.owner, draft.circle, recipient)
                InviteStatus.Sent
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) InviteStatus.Denied
                else InviteStatus.Failed
            } catch (_: Exception) {
                InviteStatus.Failed
            }
            invitation.value = draft.copy(status = status, recipient = recipient.value)
        }
    }

    init {
        viewModelScope.launch {
            identity.accounts.collect {
                job?.cancel()
                sending?.cancel()
                sheetJob?.cancel()
                sheet.value = null
                invitation.value = null
                current.value = CreationState()
            }
        }
    }

    fun observeMemberships(owner: CardCircleId) = memberships.observe(owner)

    suspend fun loadOwned(owner: CardCircleId): UiState<List<OwnedCircle>> = try {
        UiState.Content(repository.activeCircles(owner))
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (e: FirebaseFirestoreException) {
        UiState.Failure(when (e.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED -> AppError.ACCESS_DENIED
            FirebaseFirestoreException.Code.UNAVAILABLE -> AppError.NETWORK_UNAVAILABLE
            else -> AppError.UNEXPECTED
        })
    } catch (_: Exception) {
        UiState.Failure(AppError.UNEXPECTED)
    }

    fun reset() {
        if (current.value.status != CreationStatus.Saving) current.value = CreationState()
    }

    fun create(owner: CardCircleId, draft: CircleDraft) {
        if (job?.isActive == true) return
        current.value = CreationState(owner, CreationStatus.Saving)
        job = viewModelScope.launch {
            val result = try {
                if (repository.create(owner, draft) == null) CreationStatus.Full else CreationStatus.Created
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: DuplicateCircleName) {
                CreationStatus.Duplicate
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) CreationStatus.Denied
                else CreationStatus.Failed
            } catch (_: Exception) {
                CreationStatus.Failed
            }
            current.value = CreationState(owner, result, draft.name.trim())
        }
    }
}
