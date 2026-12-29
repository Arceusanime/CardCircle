package com.slabs.cardcircle.feature.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.slabs.cardcircle.feature.identity.CardCircleId
import com.slabs.cardcircle.feature.identity.IdentityPanel
import com.slabs.cardcircle.navigation.SignOutAction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.ui.UiState
import com.slabs.cardcircle.core.ui.components.*
import com.slabs.cardcircle.core.ui.theme.Spacing
import java.text.DateFormat
import java.util.Date

@Composable
internal fun ProfilePanel(state: ProfileState, retry: () -> Unit, save: (String) -> Unit) {
    when (val account = state.account) {
        UiState.Loading -> LoadingState(stringResource(R.string.profile_loading))
        is UiState.Failure -> {
            Text(stringResource(R.string.profile_unavailable))
            TextButton(onClick = retry) { Text(stringResource(R.string.identity_retry)) }
        }
        is UiState.Content -> {
            val profile = account.value
            GoogleProfileHeader(profile)
            Spacer(Modifier.height(Spacing.inset))
            var editing by remember(profile) { mutableStateOf(false) }
            val name = profile.displayName ?: profile.fullName.orEmpty()
            if (editing || state.saving) {
                var draft by remember(profile) { mutableStateOf(name) }
                val valid = validDisplayName(draft)
                InputField(stringResource(R.string.display_name), draft, { draft = it },
                    Modifier.fillMaxWidth(), if (valid) null else stringResource(R.string.invalid_name),
                    enabled = !state.saving)
                if (state.saveFailed) Text(stringResource(R.string.name_save_failed),
                    color = MaterialTheme.colorScheme.error)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton({ editing = false }, enabled = !state.saving) {
                        Text(stringResource(android.R.string.cancel))
                    }
                    TextButton({ save(draft) }, enabled = valid && !state.saving &&
                        draft.trim() != profile.displayName) {
                        Text(stringResource(if (state.saving) R.string.saving_name else R.string.save_name))
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.display_name), style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(name.ifBlank { stringResource(R.string.name_unset) })
                    }
                    TextButton({ editing = true }) { Text(stringResource(R.string.edit_name)) }
                }
            }
        }
    }
    HorizontalDivider(Modifier.padding(vertical = Spacing.inset))
}

@Composable
private fun GoogleProfileHeader(profile: Profile) {
    val fullName = profile.fullName ?: stringResource(R.string.google_account)
    Row(verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.inset)) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center) {
            Text(fullName.take(1), style = MaterialTheme.typography.titleLarge)
            if (profile.photo != null) {
                val context = LocalContext.current
                AsyncImage(remember(profile.photo, context) {
                    ImageRequest.Builder(context).data(profile.photo)
                        .diskCachePolicy(CachePolicy.DISABLED).build()
                }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(fullName, style = MaterialTheme.typography.titleMedium)
            profile.email?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            profile.createdAt?.let {
                val date = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it))
                Text(stringResource(R.string.member_since, date),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

internal fun reviewDraft(profile: Profile) = sharedName(profile.displayName, profile.fullName).orEmpty()

@Composable
internal fun ProfileReview(
    state: ProfileState, identity: UiState<CardCircleId>, retryIdentity: () -> Unit,
    reload: () -> Unit, save: (String) -> Unit, signOut: () -> Unit, complete: () -> Unit
) {
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().imePadding().verticalScroll(rememberScrollState())
            .padding(Spacing.panel), verticalArrangement = Arrangement.spacedBy(Spacing.inset)) {
            Spacer(Modifier.height(Spacing.section))
            Text(stringResource(R.string.review_profile), style = MaterialTheme.typography.headlineLarge)
            when (val account = state.account) {
                UiState.Loading -> LoadingState(stringResource(R.string.profile_loading))
                is UiState.Failure -> {
                    Text(stringResource(R.string.profile_unavailable))
                    TextButton(onClick = reload) { Text(stringResource(R.string.identity_retry)) }
                }
                is UiState.Content -> {
                    val profile = account.value
                    if (profile.displayName != null) {
                        // Includes a save confirmed by the server just before process death.
                        LaunchedEffect(Unit) { complete() }
                        return@Column
                    }
                    GoogleProfileHeader(profile)
                    HorizontalDivider()
                    var draft by remember(profile) { mutableStateOf(reviewDraft(profile)) }
                    val valid = validDisplayName(draft.trim())
                    InputField(stringResource(R.string.display_name), draft, { draft = it },
                        Modifier.fillMaxWidth(), if (valid) null else stringResource(R.string.invalid_name),
                        enabled = !state.saving)
                    Text(stringResource(R.string.review_visibility), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (state.saveFailed) Text(stringResource(R.string.name_save_failed),
                        color = MaterialTheme.colorScheme.error)
                    when {
                        identity !is UiState.Content -> IdentityPanel(identity, retryIdentity)
                        state.saving -> LoadingState(stringResource(R.string.saving_name))
                        else -> ActionButton(stringResource(R.string.review_continue),
                            { save(draft.trim()) }, Modifier.fillMaxWidth(), enabled = valid)
                    }
                }
            }
            if (!state.saving) SignOutAction(signOut)
        }
    }
}
