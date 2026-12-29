package com.slabs.cardcircle.feature.profile

import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.findViewTreeLifecycleOwner
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.ui.UiState
import kotlinx.coroutines.flow.catch

internal class NameContext(val code: String, val model: ProfileViewModel)
private val LocalNames = staticCompositionLocalOf<NameContext?> { null }

@Composable
internal fun WithNames(code: String?, model: ProfileViewModel, content: @Composable () -> Unit) {
    val context = remember(code, model) { code?.let { NameContext(it, model) } }
    val profile by model.state.collectAsState()
    val ready = profile.account is UiState.Content
    var failed by remember(code) { mutableStateOf(false) }
    var retry by remember(code) { mutableIntStateOf(0) }
    LaunchedEffect(code, ready, retry) {
        if (code != null && ready) failed = !model.sync(code)
    }
    CompositionLocalProvider(LocalNames provides context) {
        content()
        if (failed) androidx.compose.material3.AlertDialog(
            onDismissRequest = { failed = false },
            text = { androidx.compose.material3.Text(stringResource(R.string.name_sync_failed)) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { failed = false; retry++ }) {
                androidx.compose.material3.Text(stringResource(R.string.identity_retry))
            } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { failed = false }) {
                androidx.compose.material3.Text(stringResource(R.string.close))
            } }
        )
    }
}

@Composable
internal fun participantName(circle: String, target: String): String {
    val fallback = stringResource(R.string.name_unavailable)
    val context = LocalNames.current ?: return fallback
    if (target == context.code) {
        val state by context.model.state.collectAsState()
        val me = (state.account as? UiState.Content)?.value
        return sharedName(me?.displayName, me?.fullName) ?: fallback
    }
    val lifecycle = checkNotNull(LocalView.current.findViewTreeLifecycleOwner()).lifecycle
    var active by remember { mutableStateOf(false) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, _ -> active = lifecycle.currentState == Lifecycle.State.RESUMED }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    if (!active) return fallback
    return key(context, circle, target) {
        val stream = remember { context.model.observeName(circle, target).catch { emit(null) } }
        stream.collectAsState(initial = null).value ?: fallback
    }
}
