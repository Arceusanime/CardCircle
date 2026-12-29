package com.slabs.cardcircle.feature.access

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.findViewTreeLifecycleOwner
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.ui.theme.Spacing
import com.slabs.cardcircle.feature.access.domain.AccessPolicy
import com.slabs.cardcircle.feature.identity.CardCircleId
import com.slabs.cardcircle.feature.wallet.GeneratedDemo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
internal fun MemberReveal(user: CardCircleId, item: AccessRequest, model: AccessViewModel,
    verify: suspend () -> Boolean) {
    val lifecycle = checkNotNull(LocalView.current.findViewTreeLifecycleOwner()).lifecycle
    val scope = rememberCoroutineScope()
    var details by remember { mutableStateOf<GeneratedDemo?>(null) }
    var error by remember { mutableStateOf<Int?>(null) }
    var prompt by remember { mutableStateOf(false) }
    var read by remember { mutableStateOf<Job?>(null) }
    fun hide() {
        read?.cancel()
        read = null
        details = null
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) hide()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); hide() }
    }
    val until = AccessPolicy.grantUntilMs(checkNotNull(item.decision))
    Text(stringResource(R.string.access_until, DateFormat.getDateTimeInstance(
        DateFormat.MEDIUM, DateFormat.SHORT).format(Date(until))))
    Button(enabled = !prompt && read == null, onClick = {
        error = null
        prompt = true
        scope.launch {
            try {
                if (!verify() || lifecycle.currentState != Lifecycle.State.RESUMED) {
                    error = R.string.demo_auth_failed
                } else {
                    read = scope.launch {
                        try {
                            model.details(user, item).collect { demo ->
                                if (lifecycle.currentState == Lifecycle.State.RESUMED &&
                                    item.canReveal(user.value, System.currentTimeMillis())) details = demo
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            details = null
                            read = null
                            error = R.string.demo_read_failed
                        }
                    }
                }
            } finally { prompt = false }
        }
    }) { Text(stringResource(R.string.reveal_demo)) }
    error?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
    if (read != null && details == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        TextButton(onClick = { hide() }) { Text(stringResource(android.R.string.cancel)) }
    }
    val visible = details ?: return
    Dialog(onDismissRequest = { hide() },
        properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn)) {
        Surface(shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.padding(Spacing.panel), verticalArrangement = Arrangement.spacedBy(Spacing.inset)) {
                Text(stringResource(R.string.non_payable), style = MaterialTheme.typography.titleLarge)
                Text(visible.demoId, fontFamily = FontFamily.Monospace)
                Text(stringResource(R.string.demo_fields, visible.demoExpiry, visible.demoCode),
                    fontFamily = FontFamily.Monospace)
                TextButton(onClick = { hide() }) { Text(stringResource(R.string.close)) }
            }
        }
    }
}

