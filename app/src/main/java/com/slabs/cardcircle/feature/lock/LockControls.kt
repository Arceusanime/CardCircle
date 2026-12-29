package com.slabs.cardcircle.feature.lock

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.ui.components.ActionButton
import com.slabs.cardcircle.core.ui.theme.Spacing

@Composable
internal fun LockSetting(state: LockSession, message: String?, authenticate: () -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(state.enabled, enabled = state.pending == null,
        role = Role.Switch, onValueChange = { authenticate() }).padding(vertical = Spacing.inset),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = Spacing.inset)) {
            Text(stringResource(R.string.app_lock), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.lock_summary), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = state.enabled, onCheckedChange = null, enabled = state.pending == null)
    }
    if (message != null) Text(message, color = MaterialTheme.colorScheme.error)
}

@Composable
internal fun LockedScreen(state: LockSession, message: String?, authenticate: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding().padding(Spacing.panel),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(Spacing.inset))
            Text(message ?: stringResource(R.string.locked), textAlign = TextAlign.Center)
            Spacer(Modifier.height(Spacing.section))
            ActionButton(stringResource(R.string.unlock_title), authenticate,
                Modifier.fillMaxWidth(), enabled = state.pending == null)
        }
    }
}
