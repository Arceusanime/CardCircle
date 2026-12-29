package com.slabs.cardcircle.feature.wallet

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.findViewTreeLifecycleOwner
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.ui.components.*
import com.slabs.cardcircle.core.ui.theme.Spacing
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun CardReveal(card: WalletCard, metal: CardMetal,
    update: suspend (WalletCard, CardChange) -> WalletWriteStatus,
    archive: suspend (WalletCard) -> ArchiveResult,
    reveal: suspend () -> GeneratedDemo?, close: () -> Unit) {
    val lifecycle = checkNotNull(LocalView.current.findViewTreeLifecycleOwner()).lifecycle
    var original by remember { mutableStateOf<WalletCard?>(null) }
    var confirming by remember { mutableStateOf<WalletCard?>(null) }
    var status by remember { mutableStateOf(WalletWriteStatus.Ready) }
    var details by remember(card.frozen) { mutableStateOf<GeneratedDemo?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) details = null
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    var archiveTarget by remember { mutableStateOf<WalletCard?>(null) }
    var result by remember { mutableStateOf(ArchiveResult.Ready) }
    val saving = status == WalletWriteStatus.Saving || result == ArchiveResult.Saving
    fun submit(before: WalletCard, change: CardChange) {
        if (status == WalletWriteStatus.Saving) return
        status = WalletWriteStatus.Saving
        scope.launch {
            status = update(before, change)
            if (status == WalletWriteStatus.Saved || status == WalletWriteStatus.Conflict) {
                original = null
                confirming = null
            }
        }
    }
    fun dismiss() {
        if (saving) return
        if (archiveTarget != null) {
            archiveTarget = null
            result = ArchiveResult.Ready
        } else if (original != null || confirming != null) {
            original = null
            confirming = null
            status = WalletWriteStatus.Ready
        } else close()
    }

    Dialog(onDismissRequest = { dismiss() }, properties = DialogProperties(
        securePolicy = SecureFlagPolicy.SecureOn, usePlatformDefaultWidth = false
    )) {
        val view = LocalView.current
        val angle by animateFloatAsState(if (details == null) 0f else 180f,
            tween(460), label = "Demo card flip")
        Surface(Modifier.padding(16.dp).widthIn(max = 400.dp).fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val target = archiveTarget
                if (target != null) {
                    Text(stringResource(R.string.archive_card), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.archive_target, target.nickname, target.ending),
                        style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.archive_warning_card))
                    val explanation = when (result) {
                        ArchiveResult.Linked -> R.string.archive_linked
                        ArchiveResult.Changed -> R.string.card_conflict
                        ArchiveResult.Cancelled -> R.string.archive_cancelled
                        ArchiveResult.Failed -> R.string.archive_failed
                        ArchiveResult.Saved -> R.string.archive_saved
                        else -> null
                    }
                    explanation?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.onSurface) }
                    if (saving) CircularProgressIndicator(Modifier.size(26.dp))
                    else {
                        if (result == ArchiveResult.Ready || result == ArchiveResult.Cancelled) {
                            Button(onClick = {
                                if (result != ArchiveResult.Saving) {
                                    result = ArchiveResult.Saving
                                    scope.launch { result = archive(target) }
                                }
                            }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError)) {
                                Text(stringResource(R.string.archive_permanent))
                            }
                        }
                        TextButton(onClick = { dismiss() }) {
                            Text(stringResource(if (result == ArchiveResult.Ready) R.string.cancel_edit else R.string.close))
                        }
                    }
                    return@Column
                }
                val editing = original
                val pending = confirming
                if (editing != null) {
                    CardForm(status, editing) { submit(editing, CardChange.Edit(it)) }
                    if (!saving) TextButton(onClick = { dismiss() }) { Text(stringResource(R.string.cancel_edit)) }
                    return@Column
                }
                Spacer(Modifier.height(4.dp))
                Box(Modifier.widthIn(max = 360.dp).fillMaxWidth().graphicsLayer {
                    rotationY = if (angle > 90f) angle - 180f else angle
                    cameraDistance = 14f * density
                }) {
                    val visible = details
                    if (angle <= 90f) {
                        DemoCardStack(DemoCardFace(card.nickname, stringResource(if (card.frozen) R.string.wallet_frozen else R.string.non_payable),
                            card.ending), metal = metal)
                    } else {
                        Column(Modifier.padding(horizontal = Spacing.compact).fillMaxWidth()
                            .clip(MaterialTheme.shapes.large).background(Brush.linearGradient(metal.colors))) {
                            Spacer(Modifier.height(18.dp))
                            Spacer(Modifier.fillMaxWidth().height(32.dp).background(Color.Black))
                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                val height = maxOf(0.dp, maxWidth / 1.586f - 50.dp)
                                CompositionLocalProvider(LocalContentColor provides
                                    if (metal.dark) Color.White else Color.Black) {
                                    Column(Modifier.heightIn(min = height).padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
                                        Text(stringResource(R.string.demo_back), style = MaterialTheme.typography.labelSmall)
                                        if (visible != null) {
                                            Text(visible.demoId, fontFamily = FontFamily.Monospace,
                                                style = MaterialTheme.typography.titleMedium)
                                            Text(stringResource(R.string.demo_fields, visible.demoExpiry, visible.demoCode),
                                                style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (status == WalletWriteStatus.Saved) Text(stringResource(R.string.card_updated))
                if (status == WalletWriteStatus.Conflict) Text(stringResource(R.string.card_conflict))
                if (status == WalletWriteStatus.Denied || status == WalletWriteStatus.Failed)
                    Text(stringResource(if (status == WalletWriteStatus.Denied) R.string.wallet_denied else R.string.wallet_failed),
                        color = MaterialTheme.colorScheme.error)
                if (pending != null) {
                    Text(stringResource(if (pending.frozen) R.string.thaw_info else R.string.freeze_info))
                    if (saving) CircularProgressIndicator(Modifier.size(26.dp))
                    else {
                        Button(onClick = { submit(pending, CardChange.SetFrozen(!pending.frozen)) }) {
                            Text(stringResource(if (pending.frozen) R.string.confirm_thaw else R.string.confirm_freeze))
                        }
                        TextButton(onClick = { dismiss() }) { Text(stringResource(R.string.cancel_edit)) }
                    }
                    return@Column
                }
                error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                if (busy) CircularProgressIndicator(Modifier.size(26.dp))
                else if (!card.frozen) Button(onClick = {
                    if (details != null) details = null
                    else if (!busy) {
                        busy = true
                        error = null
                        scope.launch {
                            try {
                                val result = reveal()
                                if (result == null) error = R.string.demo_auth_failed
                                else if (lifecycle.currentState == Lifecycle.State.RESUMED) {
                                    details = result
                                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                error = R.string.demo_read_failed
                            } finally { busy = false }
                        }
                    }
                }) { Text(stringResource(if (details == null) R.string.reveal_demo else R.string.hide_demo)) }
                if (!busy && details == null) {
                    Row {
                        TextButton(onClick = {
                            error = null
                            status = WalletWriteStatus.Ready
                            original = card
                        }) { Text(stringResource(R.string.edit_demo)) }
                        TextButton(onClick = {
                            error = null
                            status = WalletWriteStatus.Ready
                            confirming = card
                        }) { Text(stringResource(if (card.frozen) R.string.thaw_demo else R.string.freeze_demo)) }
                    }
                }
                if (!busy && details == null) TextButton(onClick = {
                    status = WalletWriteStatus.Ready
                    error = null
                    archiveTarget = card
                }) { Text(stringResource(R.string.archive_card), color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = close) { Text(stringResource(R.string.close)) }
            }
        }
    }
}
