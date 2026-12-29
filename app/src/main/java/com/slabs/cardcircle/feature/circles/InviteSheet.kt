package com.slabs.cardcircle.feature.circles

import com.slabs.cardcircle.feature.profile.participantName

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.ui.components.*
import com.slabs.cardcircle.core.ui.theme.Spacing
import com.slabs.cardcircle.feature.identity.CardCircleId

internal enum class InviteStatus { Ready, Sending, Sent, Denied, Failed }
internal data class InviteState(
    val owner: CardCircleId, val circle: OwnedCircle, val label: String,
    val status: InviteStatus = InviteStatus.Ready, val recipient: String = ""
)

internal fun OwnedCircle.displayLabel(all: List<OwnedCircle>): String {
    val others = all.filter { it.name == name && it.id != id }
    if (others.isEmpty()) return name
    val length = (4..id.length).first { n -> others.none { it.id.takeLast(n) == id.takeLast(n) } }
    return name + " · " + id.takeLast(length)
}

@Composable
internal fun InviteSheet(state: InviteState, close: () -> Unit, send: (String) -> Unit) {
    val view = LocalView.current
    val focus = LocalFocusManager.current
    var input by rememberSaveable(state.owner.value, state.circle.id) { mutableStateOf(state.recipient) }
    val recipient = inviteRecipient(input, state.owner)
    ActionSheet(stringResource(R.string.invite_title, state.label), stringResource(R.string.close), close) {
        Column(Modifier.imePadding(), verticalArrangement = Arrangement.spacedBy(Spacing.inset)) {
            when (state.status) {
                InviteStatus.Sent -> {
                    Text(stringResource(R.string.invite_sent, participantName(state.circle.id, state.recipient)))
                    ActionButton(stringResource(R.string.done), close)
                }
                InviteStatus.Sending -> LoadingState(stringResource(R.string.invite_sending))
                else -> {
                    Text(stringResource(R.string.invite_help))
                    InputField(stringResource(R.string.invite_recipient), input, { input = it },
                        Modifier.fillMaxWidth(), errorMessage = when {
                            input.trim() == state.owner.value -> stringResource(R.string.invite_self)
                            input.isNotEmpty() && recipient == null -> stringResource(R.string.invite_invalid)
                            else -> null
                        })
                    if (state.recipient == input.trim() && state.status != InviteStatus.Ready) {
                        Text(stringResource(if (state.status == InviteStatus.Denied)
                            R.string.invite_denied else R.string.invite_failed),
                            color = MaterialTheme.colorScheme.error)
                    }
                    ActionButton(stringResource(R.string.invite_send), {
                        focus.clearFocus()
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        send(input)
                    }, Modifier.fillMaxWidth(), enabled = recipient != null)
                }
            }
        }
    }
}
