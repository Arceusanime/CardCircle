package com.slabs.cardcircle.feature.auth

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.ui.components.DemoCardFace
import com.slabs.cardcircle.core.ui.components.DemoCardStack
import com.slabs.cardcircle.core.ui.theme.Controls
import com.slabs.cardcircle.core.ui.theme.Spacing

@Composable
internal fun LoginScreen(state: LoginState, signIn: () -> Unit) {
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) { reveal.animateTo(1f, tween(620)) }
    val busy = state == LoginState.Choosing || state == LoginState.Verifying || state == LoginState.SigningOut
    val message = when (state) {
        LoginState.ProviderCleanupFailed -> R.string.provider_cleanup_failed
        LoginState.NoAccount -> R.string.login_account
        LoginState.Offline -> R.string.login_offline
        LoginState.Failed -> R.string.login_error
        else -> null
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.safeDrawingPadding(), contentAlignment = Alignment.Center) {
            Column(Modifier.widthIn(max = 440.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(Spacing.panel),
                horizontalAlignment = Alignment.CenterHorizontally) {
                DemoCardStack(DemoCardFace(stringResource(R.string.app_name),
                    stringResource(R.string.non_payable)), Modifier.graphicsLayer {
                    val remaining = 1f - reveal.value
                    alpha = reveal.value
                    translationY = 28.dp.toPx() * remaining
                    rotationZ = -4f * remaining
                })
                Spacer(Modifier.height(48.dp))
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.semantics { heading() })
                Spacer(Modifier.height(Spacing.compact))
                Text(stringResource(R.string.login_tagline), textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(48.dp))
                Button(onClick = signIn, enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = Controls.buttonHeight),
                    shape = Controls.buttonShape, border = BorderStroke(1.dp, Color(0xFF747775)),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White,
                        contentColor = Color(0xFF1F1F1F))) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else Image(painterResource(R.drawable.google_g), null, Modifier.size(22.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(when {
                        state == LoginState.SigningOut -> R.string.signing_out
                        busy -> R.string.signing_in
                        else -> R.string.continue_google
                    }),
                        fontSize = 14.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                }
                if (message != null) {
                    Text(stringResource(message), Modifier.padding(top = Spacing.inset)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                        color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(Spacing.inset))
                Text(stringResource(R.string.login_demo), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}
