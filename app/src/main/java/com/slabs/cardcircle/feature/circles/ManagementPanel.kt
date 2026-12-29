package com.slabs.cardcircle.feature.circles

import com.slabs.cardcircle.feature.profile.participantName

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.ui.components.LoadingState
import com.slabs.cardcircle.core.ui.theme.Spacing
import java.text.DateFormat

internal fun CircleChange.success() = when (this) {
    CircleChange.Archive -> R.string.archived_circle
    CircleChange.Leave -> R.string.left_circle
    is CircleChange.Cancel -> R.string.cancelled_invite
    is CircleChange.Remove -> R.string.removed_member
    is CircleChange.Revoke -> R.string.revoked_member
}

private fun CircleChange.action() = when (this) {
    CircleChange.Archive -> R.string.archive_circle
    CircleChange.Leave -> R.string.leave_circle
    is CircleChange.Cancel -> R.string.cancel_invite
    is CircleChange.Remove -> R.string.remove_member
    is CircleChange.Revoke -> R.string.revoke_member
}

@Composable
private fun CircleChange.warning(label: String, id: String) = when (this) {
    CircleChange.Archive -> stringResource(R.string.archive_warning, label)
    CircleChange.Leave -> stringResource(R.string.leave_warning, label)
    is CircleChange.Cancel -> stringResource(R.string.cancel_warning, participantName(id, invite.recipient.value), label)
    is CircleChange.Remove -> stringResource(R.string.remove_warning, participantName(id, person.code), label)
    is CircleChange.Revoke -> stringResource(R.string.revoke_warning, participantName(id, person.code), label)
}

@Composable
internal fun ManagementPanel(circle: CircleDetails, state: DetailState, model: CircleViewModel) {
    val data = state.management ?: return
    val owner = state.user.value == circle.creator
    val view = LocalView.current
    var confirm by remember { mutableStateOf<CircleChange?>(null) }
    if (state.saving) {
        LoadingState(stringResource(R.string.circle_updating))
        return
    }
    if (state.error == DetailIssue.Failed) {
        Text(stringResource(R.string.change_failed), color = MaterialTheme.colorScheme.error)
        TextButton(onClick = { model.openDetails(state.user, circle.id) }) {
            Text(stringResource(R.string.reload_details))
        }
    }
    HorizontalDivider()
    val dates = DateFormat.getDateInstance(DateFormat.MEDIUM)
    if (owner) {
        Text(stringResource(R.string.member_seats, data.people.size), style = MaterialTheme.typography.titleMedium)
        data.people.forEach { person ->
            Text(participantName(circle.id, person.code), style = MaterialTheme.typography.titleSmall)
            val role = when {
                person.code == circle.creator -> R.string.circle_owner
                person.status == "revoked" -> R.string.access_revoked
                else -> R.string.active_member
            }
            Text(stringResource(role, dates.format(person.since.toDate())),
                style = MaterialTheme.typography.bodySmall)
            if (person.code != circle.creator) {
                FlowRow {
                    if (person.status == "active") TextButton(onClick = { confirm = CircleChange.Revoke(person) }) {
                        Text(stringResource(R.string.revoke_member))
                    }
                    TextButton(onClick = { confirm = CircleChange.Remove(person) }) {
                        Text(stringResource(R.string.remove_member), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        HorizontalDivider()
        Text(stringResource(R.string.outgoing_invites), style = MaterialTheme.typography.titleMedium)
        if (data.pending.isEmpty()) Text(stringResource(R.string.no_outgoing))
        data.pending.forEach { invite ->
            Text(participantName(circle.id, invite.recipient.value))
            Text(stringResource(R.string.inbox_expires, dates.format(invite.expiresAt.toDate())))
            TextButton(onClick = { confirm = CircleChange.Cancel(invite) }) {
                Text(stringResource(R.string.cancel_invite))
            }
        }
    } else {
        Text(stringResource(R.string.active_member, dates.format(data.people.single().since.toDate())))
    }
    HorizontalDivider()
    val finalAction = if (owner) CircleChange.Archive else CircleChange.Leave
    TextButton(onClick = { confirm = finalAction }) {
        Text(stringResource(finalAction.action()), color = MaterialTheme.colorScheme.error)
    }
    confirm?.let { change ->
        AlertDialog(onDismissRequest = { confirm = null },
            title = { Text(stringResource(change.action())) },
            text = { Text(change.warning(circle.draft.name, circle.id)) },
            dismissButton = {
                TextButton(onClick = { confirm = null }) { Text(stringResource(R.string.cancel_edit)) }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    model.changeCircle(change)
                }) { Text(stringResource(change.action()), color = MaterialTheme.colorScheme.error) }
            })
    }
}
