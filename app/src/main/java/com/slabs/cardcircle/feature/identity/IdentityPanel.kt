package com.slabs.cardcircle.feature.identity

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.error.AppError
import com.slabs.cardcircle.core.ui.UiState
import com.slabs.cardcircle.core.ui.components.ActionButton
import com.slabs.cardcircle.core.ui.components.ActionStyle
import com.slabs.cardcircle.core.ui.components.LoadingState
import com.slabs.cardcircle.core.ui.theme.Spacing
import kotlinx.coroutines.delay

@Composable
internal fun IdentityPanel(state: UiState<CardCircleId>, retry: () -> Unit) {
    val label = stringResource(R.string.identity_label)
    Text(label, style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.height(Spacing.compact))
    when (state) {
        UiState.Loading -> LoadingState(stringResource(R.string.identity_loading))
        is UiState.Failure -> {
            val message = when (state.error) {
                AppError.NETWORK_UNAVAILABLE -> R.string.identity_offline
                AppError.ACCESS_DENIED -> R.string.identity_denied
                AppError.UNEXPECTED -> R.string.identity_error
            }
            Text(stringResource(message), color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(Spacing.compact))
            ActionButton(stringResource(R.string.identity_retry), retry, Modifier.fillMaxWidth())
        }
        is UiState.Content -> {
            val context = LocalContext.current
            val code = state.value.value
            var copied by remember(code) { mutableStateOf(false) }
            LaunchedEffect(copied) {
                if (copied) {
                    delay(1800)
                    copied = false
                }
            }
            Text(code, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(Spacing.inset))
            ActionButton(
                label = stringResource(if (copied) R.string.identity_copied else R.string.identity_copy),
                onClick = {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText(label, code))
                    copied = clipboard != null
                },
                modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                style = ActionStyle.Outlined
            )
        }
    }
    Spacer(Modifier.height(Spacing.inset))
}
