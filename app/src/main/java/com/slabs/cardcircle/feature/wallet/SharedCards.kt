package com.slabs.cardcircle.feature.wallet

import com.slabs.cardcircle.feature.access.*

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.findViewTreeLifecycleOwner
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.ui.components.*
import com.slabs.cardcircle.core.ui.theme.Spacing
import com.slabs.cardcircle.feature.identity.CardCircleId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

@Composable
internal fun <T> confirmed(source: () -> Flow<T?>): T? {
    val stream = remember { source().catch { emit(null) } }
    return stream.collectAsState(initial = null).value
}

@Composable
internal fun SharedCards(owner: CardCircleId, cards: List<WalletCard>, model: WalletViewModel, targetCircle: String?,
    access: AccessViewModel, history: AccessState) {
    val lifecycle = checkNotNull(LocalView.current.findViewTreeLifecycleOwner()).lifecycle
    var active by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ ->
            active = lifecycle.currentState == Lifecycle.State.RESUMED
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    if (!active) return
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.inset)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SectionHeading(stringResource(R.string.sharing_owned)) }
            TextButton(onClick = { refresh++ }) { Text(stringResource(R.string.share_refresh)) }
        }
        Text(stringResource(R.string.sharing_intro), style = MaterialTheme.typography.bodyMedium)
        key(owner, refresh) {
            val groups = confirmed { model.owned(owner) }
            val joined = confirmed { model.joined(owner) }?.joined
            when {
                groups == null -> Text(stringResource(R.string.share_wait))
                groups.isEmpty() -> Text(stringResource(R.string.no_owned_share))
                cards.isEmpty() -> Text(stringResource(R.string.wallet_empty))
                else -> groups.forEach { (id, name) ->
                    key("own", id) {
                        FloatingPanel(Modifier.fillMaxWidth()) {
                            SectionHeading(name)
                            val links = confirmed { model.links(id) }
                            if (links == null) Text(stringResource(R.string.share_wait))
                            else cards.forEach { card ->
                                key(card) { LinkRow(owner, id, name, card, card.id in links, model) }
                            }
                        }
                    }
                }
            }
            SectionHeading(stringResource(R.string.sharing_joined))
            val now = accessClock()
            if (history.failed) Text(stringResource(R.string.inbox_error))
            when {
                joined == null -> Text(stringResource(R.string.share_wait))
                joined.isEmpty() -> Text(stringResource(R.string.no_joined_share))
                else -> joined.sortedByDescending { it.id == targetCircle }.forEach { group ->
                    key("joined", group.id, group.creator) {
                        SectionHeading(group.name)
                        val links = confirmed { model.links(group.id) }
                        when {
                            links == null -> Text(stringResource(R.string.share_wait))
                            links.isEmpty() -> Text(stringResource(R.string.no_linked))
                            else -> links.forEach { id ->
                                key(id) {
                                    val preview = confirmed { model.preview(group.id, id, group.creator) }
                                    if (preview == null) Text(stringResource(R.string.share_unavailable))
                                    else {
                                        Text(com.slabs.cardcircle.feature.profile.participantName(group.id, preview.owner.value), style = MaterialTheme.typography.labelMedium)
                                        DemoCardStack(DemoCardFace(preview.nickname, stringResource(R.string.non_payable),
                                            preview.ending), metal = metals.getValue(preview.finish))
                                        val available = preview.availablePaise
                                        Text(if (available == null) stringResource(R.string.limit_unset)
                                            else stringResource(R.string.limit_available,
                                                java.math.BigDecimal.valueOf(available, 2).toPlainString()),
                                            style = MaterialTheme.typography.bodyMedium)
                                        AccessButton(owner, group.id, id, preview, access, history, now)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LinkRow(owner: CardCircleId, id: String, name: String, card: WalletCard,
    linked: Boolean, model: WalletViewModel) {
    var confirm by remember(linked, name) { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    val action = stringResource(if (linked) R.string.share_unlink else R.string.share_link)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(card.nickname, style = MaterialTheme.typography.titleMedium)
            Text("•••• " + card.ending, style = MaterialTheme.typography.bodyMedium)
            if (card.frozen) Text(stringResource(R.string.wallet_frozen))
        }
        if (busy) CircularProgressIndicator()
        else TextButton(enabled = linked || !card.frozen, onClick = { confirm = true }) { Text(action) }
    }
    message?.let { Text(stringResource(it), style = MaterialTheme.typography.bodySmall) }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.share_prompt, action, card.nickname, card.ending, name)) },
        text = { if (!linked) Text(stringResource(R.string.sharing_intro)) },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel_edit)) } },
        confirmButton = {
            Button(onClick = {
                confirm = false
                busy = true
                message = null
                scope.launch {
                    val result = model.share(owner, id, card, !linked)
                    message = when {
                        result != WalletWriteStatus.Saved -> R.string.share_problem
                        linked -> R.string.unshare_done
                        else -> R.string.share_done
                    }
                    busy = false
                }
            }) { Text(action) }
        }
    )
}
