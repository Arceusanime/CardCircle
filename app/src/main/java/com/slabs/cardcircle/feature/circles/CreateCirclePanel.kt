package com.slabs.cardcircle.feature.circles

import com.slabs.cardcircle.feature.profile.participantName

import android.view.HapticFeedbackConstants
import com.slabs.cardcircle.navigation.Destination
import kotlinx.coroutines.flow.catch
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.ui.UiState
import com.slabs.cardcircle.core.ui.components.*
import com.slabs.cardcircle.core.ui.theme.Spacing
import com.slabs.cardcircle.feature.identity.CardCircleId
import com.slabs.cardcircle.feature.identity.IdentityPanel

internal enum class CircleIcon(val key: String, val symbol: String, val label: Int) {
    Home("home", "🏠", R.string.icon_home),
    Friends("friends", "🤝", R.string.icon_friends),
    Travel("travel", "✈", R.string.icon_travel),
    Heart("heart", "♥", R.string.icon_heart)
}

@Composable
internal fun CreateCirclePanel(
    identity: UiState<CardCircleId>, retry: () -> Unit, model: CircleViewModel, page: Destination
) {
    if (identity !is UiState.Content) {
        IdentityPanel(identity, retry)
        return
    }
    val owner = identity.value
    val state by model.state.collectAsState()
    val status = if (state.owner == owner) state.status else CreationStatus.Ready
    val saving = status == CreationStatus.Saving
    val view = LocalView.current
    val focus = LocalFocusManager.current
    val invitation by model.inviteState.collectAsState()
    invitation?.takeIf { it.owner == owner }?.let {
        InviteSheet(it, model::closeInvite, model::sendInvite)
    }
    var existing by remember(owner.value) { mutableStateOf(emptySet<String>()) }
    key(owner.value) {
        CircleLists(owner, status, model, page) { existing = it }
    }
    if (page != Destination.AddCircle) return
    FloatingPanel(Modifier.fillMaxWidth().imePadding()) {
        if (status == CreationStatus.Created) {
            SectionHeading(stringResource(R.string.circle_created, state.createdName),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Spacer(Modifier.height(Spacing.inset))
            ActionButton(stringResource(R.string.circle_another), model::reset)
            return@FloatingPanel
        }
        var name by rememberSaveable(owner.value) { mutableStateOf("") }
        var description by rememberSaveable(owner.value) { mutableStateOf("") }
        var icon by rememberSaveable(owner.value) { mutableStateOf(CircleIcon.Home) }
        val duplicate = circleNameKey(name) in existing ||
            (status == CreationStatus.Duplicate && circleNameKey(name) == circleNameKey(state.createdName))
        val valid = !duplicate && name.isNotBlank() && name.none { it.isISOControl() }

        Spacer(Modifier.height(Spacing.compact))
        Text(stringResource(R.string.circle_info), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(Spacing.inset))
        InputField(stringResource(R.string.circle_name), name, { name = it },
            Modifier.fillMaxWidth(), enabled = !saving,
            errorMessage = when {
                duplicate -> stringResource(R.string.duplicate_circle)
                name.isNotEmpty() && !valid -> stringResource(R.string.invalid_circle)
                else -> null
            })
        Spacer(Modifier.height(Spacing.compact))
        InputField(stringResource(R.string.circle_description), description, { description = it },
            Modifier.fillMaxWidth(), enabled = !saving)
        Spacer(Modifier.height(Spacing.inset))
        IconPicker(icon, saving) { icon = it }
        Spacer(Modifier.height(Spacing.inset))
        val message = when (status) {
            CreationStatus.Full -> R.string.circle_full
            CreationStatus.Denied -> R.string.circle_denied
            CreationStatus.Failed -> R.string.circle_failed
            else -> null
        }
        if (message != null) Text(stringResource(message), color = MaterialTheme.colorScheme.error)
        if (saving) LoadingState(stringResource(R.string.circle_saving))
        else ActionButton(stringResource(R.string.create_circle), {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            focus.clearFocus()
            model.create(owner, CircleDraft(name, description, icon.key))
        }, Modifier.fillMaxWidth(), enabled = valid)
    }
}

@Composable
private fun CircleLists(owner: CardCircleId, status: CreationStatus, model: CircleViewModel, page: Destination, onNames: (Set<String>) -> Unit) {
    var refresh by remember { mutableIntStateOf(0) }
    val revision by model.revision.collectAsState()
    val detail by model.details.collectAsState()
    detail?.takeIf { it.user == owner }?.let { CircleDetailSheet(it, model) }
    val circles by produceState<UiState<List<OwnedCircle>>>(UiState.Loading, refresh, status, revision) {
        if (page == Destination.Joined || status == CreationStatus.Saving) return@produceState
        value = UiState.Loading
        val loaded = model.loadOwned(owner)
        value = loaded
        if (loaded is UiState.Content) onNames(loaded.value.map { circleNameKey(it.name) }.toSet())
    }
    if (page == Destination.AddCircle) return
    val memberships by produceState<UiState<Memberships>>(UiState.Loading, refresh, revision) {
        value = UiState.Loading
        model.observeMemberships(owner).catch {
            value = UiState.Failure(com.slabs.cardcircle.core.error.AppError.UNEXPECTED)
        }.collect { data ->
            value = if (data == null) UiState.Loading else UiState.Content(data)
        }
    }
    if (page == Destination.Circles) {
        SectionHeading(stringResource(R.string.owned_circles))
        Spacer(Modifier.height(Spacing.compact))
        when (val result = circles) {
            UiState.Loading -> LoadingState(stringResource(R.string.loading_circles))
            is UiState.Failure -> {
                Text(stringResource(R.string.load_circles_failed), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { refresh++ }) { Text(stringResource(R.string.retry_circles)) }
            }
            is UiState.Content -> {
                if (result.value.isEmpty()) Text(stringResource(R.string.no_owned_circles))
                else FloatingPanel(Modifier.fillMaxWidth()) {
                    result.value.forEachIndexed { index, circle ->
                        if (index > 0) HorizontalDivider(Modifier.padding(vertical = Spacing.inset))
                        val label = circle.displayLabel(result.value)
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Spacing.compact)) {
                            val icon = CircleIcon.entries.find { it.key == circle.iconKey }
                            Text(icon?.symbol ?: "CC", style = MaterialTheme.typography.titleMedium)
                            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { model.openInvite(owner, circle, label) }) {
                                Text(stringResource(R.string.invite_member))
                            }
                        }
                        TextButton(onClick = { model.openDetails(owner, circle.id) }) {
                            Text(stringResource(R.string.manage_circle))
                        }
                        val roster = (memberships as? UiState.Content)?.value?.rosters?.get(circle.id)
                        if (roster != null) {
                            Text(stringResource(R.string.circle_member_count, roster.size),
                                style = MaterialTheme.typography.labelLarge)
                            roster.filterNot { it == owner.value }.sorted().forEach { code ->
                                Text(participantName(circle.id, code), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(Spacing.section))
        return
    }
    Spacer(Modifier.height(Spacing.compact))
    when (val result = memberships) {
        UiState.Loading -> LoadingState(stringResource(R.string.checking_memberships))
        is UiState.Failure -> {
            Text(stringResource(R.string.membership_error), color = MaterialTheme.colorScheme.error)
            TextButton(onClick = { refresh++ }) { Text(stringResource(R.string.identity_retry)) }
        }
        is UiState.Content -> {
            if (result.value.joined.isEmpty()) Text(stringResource(R.string.no_joined_circles))
            else FloatingPanel(Modifier.fillMaxWidth()) {
                result.value.joined.forEachIndexed { index, circle ->
                    if (index > 0) HorizontalDivider(Modifier.padding(vertical = Spacing.inset))
                    Text(circle.name, style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { model.openDetails(owner, circle.id) }) {
                        Text(stringResource(R.string.circle_details))
                    }
                    Text(stringResource(R.string.circle_creator_id, participantName(circle.id, circle.creator)),
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
    Spacer(Modifier.height(Spacing.section))
}

@Composable
internal fun IconPicker(icon: CircleIcon, saving: Boolean, select: (CircleIcon) -> Unit) {
        val view = LocalView.current
        Text(stringResource(R.string.circle_icon), style = MaterialTheme.typography.labelLarge)
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
            CircleIcon.entries.forEach { choice ->
                val label = stringResource(choice.label)
                FilledIconToggleButton(checked = icon == choice, enabled = !saving,
                    modifier = Modifier.semantics { contentDescription = label },
                    onCheckedChange = {
                        if (it) {
                            select(choice)
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        }
                    }) { Text(choice.symbol, style = MaterialTheme.typography.titleLarge) }
            }
        }
}
