package com.slabs.cardcircle.feature.access

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.ui.components.*
import com.slabs.cardcircle.core.ui.theme.Spacing
import com.slabs.cardcircle.feature.access.domain.AccessPolicy
import com.slabs.cardcircle.feature.circles.InboxFilter
import com.slabs.cardcircle.feature.identity.CardCircleId
import com.slabs.cardcircle.feature.profile.participantName
import com.slabs.cardcircle.feature.wallet.MaskedPreview
import com.slabs.cardcircle.feature.wallet.metals
import java.math.BigDecimal
import java.text.DateFormat
import java.util.Date
import java.util.TimeZone
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.slabs.cardcircle.feature.wallet.WalletCard
import com.slabs.cardcircle.feature.wallet.availablePaise

private const val DAY = 86400000L
private fun dateLabel(day: Long) = DateFormat.getDateInstance(DateFormat.MEDIUM).apply {
    timeZone = TimeZone.getTimeZone("UTC")
}.format(Date(day * DAY))

@Composable
internal fun accessClock(): Long {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1000)
        }
    }
    return now
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AccessButton(user: CardCircleId, circle: String, card: String, preview: MaskedPreview,
    model: AccessViewModel, state: AccessState, now: Long) {
    val available = preview.availablePaise ?: return
    val latest = state.requests?.firstOrNull { it.card == card && it.member == user.value }
    val status = latest?.stateAt(now)
    val view = LocalView.current
    var open by remember { mutableStateOf(false) }
    val result = if (state.card == card) state.sendStatus else SendStatus.Idle
    val sending = state.sendStatus == SendStatus.Sending
    when (status) {
        "pending" -> Text(stringResource(R.string.access_pending))
        "approved" -> Text(stringResource(R.string.notice_access_approved))
        else -> ActionButton(stringResource(R.string.ask_access), {
            model.clear()
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            open = true
        }, Modifier.fillMaxWidth(), enabled = available > 0 && !sending && state.requests != null)
    }
    if (!open) return
    val close: () -> Unit = { if (!sending) { open = false; model.clear() } }
    RequestSheet(preview, participantName(circle, preview.owner.value), now, result, close) { terms ->
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        model.submit(user, preview.owner.value, circle, card, terms)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RequestSheet(preview: MaskedPreview, ownerName: String, now: Long, result: SendStatus,
    close: () -> Unit, submit: (RequestTerms) -> Unit) {
    val available = preview.availablePaise ?: return
    val sending = result == SendStatus.Sending
    ModalBottomSheet(onDismissRequest = close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true,
            confirmValueChange = { it != SheetValue.Hidden || !sending })) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
            .padding(Spacing.panel), verticalArrangement = Arrangement.spacedBy(Spacing.inset)) {
            if (result == SendStatus.Sent) {
                SectionHeading(stringResource(R.string.access_sent))
                Text(stringResource(R.string.access_sent_hint))
                ActionButton(stringResource(R.string.close), close, Modifier.fillMaxWidth())
            } else {
                SectionHeading(stringResource(R.string.ask_access))
                Text(ownerName)
                DemoCardStack(DemoCardFace(preview.nickname, stringResource(R.string.non_payable),
                    preview.ending), metal = metals.getValue(preview.finish))
                Text(stringResource(R.string.limit_available, BigDecimal.valueOf(available, 2).toPlainString()))
                RequestFields(available, now, sending, result == SendStatus.Failed, submit)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RequestFields(available: Long, now: Long, busy: Boolean, failed: Boolean, send: (RequestTerms) -> Unit) {
    var amount by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var day by remember { mutableStateOf<Long?>(null) }
    var picking by remember { mutableStateOf(false) }
    val paise = AccessPolicy.amountPaise(amount)
    val clean = AccessPolicy.reason(reason)
    val terms = if (paise != null && clean != null && day != null) RequestTerms(paise, clean, checkNotNull(day)) else null
    val invalid = amount.isNotEmpty() && (paise == null || paise > available)
    OutlinedTextField(amount, { amount = it }, Modifier.fillMaxWidth(), enabled = !busy,
        singleLine = true, label = { Text(stringResource(R.string.access_amount)) },
        isError = invalid, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
    if (invalid) Text(stringResource(R.string.access_amount_error), color = MaterialTheme.colorScheme.error)
    OutlinedTextField(reason, { if (it.codePointCount(0, it.length) <= 200) reason = it },
        Modifier.fillMaxWidth(), enabled = !busy, label = { Text(stringResource(R.string.access_reason)) },
        supportingText = { Text(reason.codePointCount(0, reason.length).toString() + "/200") })
    OutlinedButton({ picking = true }, Modifier.fillMaxWidth(), enabled = !busy) {
        Text(day?.let(::dateLabel) ?: stringResource(R.string.access_return))
    }
    if (picking) {
        val tomorrow = AccessPolicy.indiaDay(now) + 1
        val picker = rememberDatePickerState(initialSelectedDateMillis = (day ?: tomorrow) * DAY,
            selectableDates = remember(tomorrow) {
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis / DAY in tomorrow..(tomorrow + 89)
                }
            })
        DatePickerDialog(onDismissRequest = { picking = false }, confirmButton = {
            TextButton({ day = picker.selectedDateMillis?.div(DAY); picking = false },
                enabled = picker.selectedDateMillis != null) { Text(stringResource(android.R.string.ok)) }
        }, dismissButton = {
            TextButton({ picking = false }) { Text(stringResource(android.R.string.cancel)) }
        }) { DatePicker(picker) }
    }
    Text(stringResource(R.string.access_duration), style = MaterialTheme.typography.bodySmall)
    if (failed) Text(stringResource(R.string.access_send_failed), color = MaterialTheme.colorScheme.error)
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    ActionButton(stringResource(R.string.access_send), { terms?.let(send) }, Modifier.fillMaxWidth(),
        enabled = !busy && terms?.valid(available, now) == true)
}

@Composable
internal fun AccessHistory(user: CardCircleId, state: AccessState, filter: InboxFilter,
    model: AccessViewModel, cards: List<WalletCard>, verify: suspend () -> Boolean,
    verifyReveal: suspend () -> Boolean, target: String?, invites: Boolean, changeFilter: (Boolean) -> Unit, retry: () -> Unit, invitations: @Composable () -> Unit) {
    val now = accessClock()
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.compact)) {
        FilterChip(!invites, { changeFilter(false) }, label = { Text(stringResource(R.string.access_history)) })
        FilterChip(invites, { changeFilter(true) }, label = { Text(stringResource(R.string.access_invites)) })
    }
    Spacer(Modifier.height(Spacing.inset))
    if (invites) { invitations(); return }
    val rows = state.requests?.filter {
        when (filter) {
            InboxFilter.All -> true
            InboxFilter.Pending -> it.stateAt(now) == "pending"
            InboxFilter.Expired -> it.stateAt(now) == "expired"
        }
    }?.sortedByDescending { it.circle == target }
    when {
        rows == null -> {
            Text(stringResource(if (state.failed) R.string.inbox_error else R.string.inbox_waiting))
            TextButton(retry) { Text(stringResource(R.string.identity_retry)) }
        }
        rows.isEmpty() -> Text(stringResource(R.string.access_empty))
        else -> rows.forEach { item ->
            key(item.id) {
                val sent = item.member == user.value
                val name = participantName(item.circle, if (sent) item.owner else item.member)
                val label = when (item.stateAt(now)) {
                    "pending" -> R.string.access_pending
                    "expired" -> R.string.access_expired
                    "approved" -> R.string.notice_access_approved
                    "rejected" -> R.string.notice_access_rejected
                    "revoked" -> R.string.notice_access_revoked
                    "cancelled" -> R.string.notice_access_cancelled
                    else -> R.string.access_ended
                }
                FloatingPanel(Modifier.fillMaxWidth()) {
                    Text(stringResource(if (sent) R.string.access_to else R.string.access_from, name))
                    Text(stringResource(R.string.access_value, BigDecimal.valueOf(item.amount, 2).toPlainString()),
                        style = MaterialTheme.typography.headlineMedium)
                    val card = cards.firstOrNull { it.id == item.card }
                    card?.let { Text(it.nickname + " •••• " + it.ending) }
                    Text(item.reason)
                    Text(stringResource(R.string.access_due, dateLabel(item.returnDay)))
                    Text(stringResource(label), style = MaterialTheme.typography.labelLarge)
                    RequestActions(user, item, name, now, model, card, verify)
                    if (item.canReveal(user.value, now)) MemberReveal(user, item, model, verifyReveal)
                }
                Spacer(Modifier.height(Spacing.inset))
            }
        }
    }
}


@Composable
private fun RequestActions(user: CardCircleId, item: AccessRequest, name: String, now: Long,
    model: AccessViewModel, card: WalletCard?, verify: suspend () -> Boolean) {
    val actions = AccessDecision.entries.filter { it.allowed(item, user.value, now) }
    if (actions.isEmpty()) return
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf<AccessDecision?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val view = LocalView.current
    val enough = (card?.availablePaise ?: 0L) >= item.amount && card?.frozen == false
    if (AccessDecision.Approve in actions && card != null && !enough)
        Text(stringResource(R.string.access_no_capacity), color = MaterialTheme.colorScheme.error)
    if (failed) Text(stringResource(R.string.access_decision_error), color = MaterialTheme.colorScheme.error)
    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.compact)) {
        actions.forEach { action ->
            OutlinedButton(onClick = { confirm = action }, enabled = !busy &&
                (action != AccessDecision.Approve || enough)) { Text(stringResource(action.label())) }
        }
    }
    val decision = confirm ?: return
    AlertDialog(onDismissRequest = { confirm = null },
        title = { Text(stringResource(decision.label())) },
        text = {
            Column {
                Text(name)
                card?.let { Text(it.nickname + " •••• " + it.ending) }
                Text(stringResource(R.string.access_value, BigDecimal.valueOf(item.amount, 2).toPlainString()))
                Text(item.reason)
                Text(stringResource(R.string.access_due, dateLabel(item.returnDay)))
                if (decision == AccessDecision.Approve) Text(stringResource(R.string.access_commit))
            }
        },
        dismissButton = { TextButton({ confirm = null }) { Text(stringResource(android.R.string.cancel)) } },
        confirmButton = {
            Button(onClick = {
                confirm = null
                busy = true
                failed = false
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                scope.launch {
                    try { failed = model.decide(user, item, decision, verify) == AccessResult.Failed }
                    finally { busy = false }
                }
            }) { Text(stringResource(decision.label())) }
        })
}

private fun AccessDecision.label() = when (this) {
    AccessDecision.Approve -> R.string.access_approve
    AccessDecision.Reject -> R.string.access_reject
    AccessDecision.Revoke -> R.string.access_revoke
    AccessDecision.Cancel -> R.string.access_cancel
}

