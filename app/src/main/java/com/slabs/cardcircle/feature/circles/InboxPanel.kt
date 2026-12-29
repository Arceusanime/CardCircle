package com.slabs.cardcircle.feature.circles

import com.slabs.cardcircle.feature.profile.participantName

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.ui.components.*
import com.slabs.cardcircle.core.ui.theme.Spacing
import java.text.DateFormat

@Composable
internal fun InboxPanel(state: InboxState, retry: () -> Unit, model: InboxViewModel, filter: InboxFilter = InboxFilter.All, targetCircle: String? = null) {
    val view = LocalView.current
    SectionHeading(stringResource(R.string.inbox_title))
    Spacer(Modifier.height(Spacing.inset))
    state.result?.let { result ->
        val message = when (result) {
            DecisionResult.Joined -> R.string.inbox_joined
            DecisionResult.Declined -> R.string.inbox_declined
            DecisionResult.Unavailable -> R.string.inbox_unavailable
            DecisionResult.Failed -> R.string.inbox_failed
        }
        AlertDialog(onDismissRequest = model::dismiss,
            text = { Text(stringResource(message, state.name)) },
            confirmButton = { TextButton(onClick = model::dismiss) { Text(stringResource(R.string.done)) } })
    }
    when (state.status) {
        InboxStatus.Loading -> LoadingState(stringResource(R.string.inbox_loading))
        InboxStatus.Waiting, InboxStatus.Failed -> {
            Text(stringResource(if (state.status == InboxStatus.Waiting) R.string.inbox_waiting
                else R.string.inbox_error))
            TextButton(onClick = retry) { Text(stringResource(R.string.identity_retry)) }
        }
        InboxStatus.Ready -> {
            val items = state.filtered(filter).sortedByDescending { it.circleId == targetCircle }
            if (items.isEmpty()) {
                val emptyLabel = when (filter) {
                    InboxFilter.All -> R.string.no_invites
                    InboxFilter.Pending -> R.string.inbox_empty
                    InboxFilter.Expired -> R.string.no_expired_invites
                }
                FloatingPanel(Modifier.fillMaxWidth()) { Text(stringResource(emptyLabel)) }
            }
            for (item in items) {
                val expired = item.expired(state.now)
                val date = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                    .format(item.expiresAt.toDate())
                FloatingPanel(Modifier.fillMaxWidth()) {
                    Text(item.name, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(Spacing.compact))
                    Text(stringResource(R.string.inbox_from, participantName(item.circleId, item.creator)))
                    val status = when (item.status) {
                        "accepted" -> stringResource(R.string.status_accepted)
                        "declined" -> stringResource(R.string.status_declined)
                        "cancelled" -> stringResource(R.string.status_cancelled)
                        else -> stringResource(if (expired) R.string.inbox_expired else R.string.inbox_expires, date)
                    }
                    Text(status,
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (item.actionable(state.now)) {
                        Spacer(Modifier.height(Spacing.inset))
                        if (state.busy == item) LoadingState(stringResource(R.string.inbox_saving))
                        else {
                            fun choose(decision: Decision) {
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                model.decide(item, decision)
                            }
                            ActionButton(stringResource(R.string.inbox_accept), { choose(Decision.Accept) },
                                Modifier.fillMaxWidth(), enabled = state.busy == null)
                            TextButton(onClick = { choose(Decision.Decline) },
                                modifier = Modifier.fillMaxWidth(), enabled = state.busy == null) {
                                Text(stringResource(R.string.inbox_decline))
                            }
                        }
                    }
                }
                Spacer(Modifier.height(Spacing.inset))
            }
        }
    }
}
