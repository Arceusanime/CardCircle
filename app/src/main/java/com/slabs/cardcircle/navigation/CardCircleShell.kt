package com.slabs.cardcircle.navigation

import android.view.HapticFeedbackConstants
import androidx.compose.animation.*
import androidx.compose.ui.graphics.TransformOrigin
import com.slabs.cardcircle.feature.circles.InboxFilter
import androidx.compose.animation.core.tween
import androidx.compose.ui.platform.LocalView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.Modifier

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.ui.components.*
import com.slabs.cardcircle.core.ui.theme.Spacing
import com.slabs.cardcircle.core.ui.theme.ThemeMode
import com.slabs.cardcircle.core.ui.UiState
import com.slabs.cardcircle.feature.identity.CardCircleId
import com.slabs.cardcircle.feature.identity.IdentityPanel

@Composable
internal fun CardCircleShell(
    mode: ThemeMode,
    identity: UiState<CardCircleId>,
    retryIdentity: () -> Unit,
    pending: Int,
    displayName: String?,
    unread: Int,
    notifications: @Composable (() -> Unit, (Destination) -> Unit) -> Unit,
    walletPanel: @Composable (Destination, (Destination) -> Unit) -> Unit,
    requestsPanel: @Composable (InboxFilter) -> Unit,
    circlePanel: @Composable (Destination) -> Unit,
    profilePanel: @Composable () -> Unit,
    lockSetting: @Composable () -> Unit,
    onSignOut: () -> Unit,
    select: (ThemeMode) -> Unit
) {
    var active by rememberSaveable { mutableStateOf(Destination.Home) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(Destination.Home) }
    var compact by remember(tab) { mutableStateOf(false) }
    val view = LocalView.current
    fun tick() { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
    val navigate: (Destination) -> Unit = {
        searching = false
        if (it.section in Destination.tabs) tab = it
        active = it
    }
    val choose: (Destination) -> Unit = {
        if (active != it) tick()
        navigate(it)
    }
    var showingNotices by rememberSaveable { mutableStateOf(false) }
    if (showingNotices) {
        notifications({ showingNotices = false }) { destination ->
            showingNotices = false
            choose(destination)
        }
        return
    }
    val back = { navigate(if (active == Destination.Profile) tab else active.parent ?: Destination.Home) }
    BackHandler(enabled = active != Destination.Home && !searching, onBack = back)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedContent(tab, Modifier.weight(1f).fillMaxWidth().dockGestures(tab) { compact = it }, contentAlignment = Alignment.TopCenter,
                transitionSpec = {
                    val returning = targetState == Destination.Home
                    val root = if (returning) initialState.section else targetState.section
                    val changingSection = initialState.section != targetState.section
                    val pivot = TransformOrigin(when (root) {
                        Destination.Cards -> .31f
                        Destination.Circles -> .50f
                        Destination.Requests -> .69f
                        else -> .5f
                    }, 1f)
                    if (changingSection) {
                        (fadeIn(tween(210, 45)) + scaleIn(tween(370),
                            initialScale = if (returning) .96f else .68f, transformOrigin = pivot))
                            .togetherWith(fadeOut(tween(155)) + scaleOut(tween(260),
                                targetScale = if (returning) .68f else .97f, transformOrigin = pivot))
                    } else {
                        val direction = if (root.options.indexOf(targetState) > root.options.indexOf(initialState)) 1 else -1
                        (fadeIn(tween(190, 40)) + slideInHorizontally(tween(295)) { direction * it / 6 })
                            .togetherWith(fadeOut(tween(130)) + slideOutHorizontally(tween(220)) { -direction * it / 7 })
                    }
                }, label = "Section content") { page ->
                val scroll = rememberScrollState()
                val background = MaterialTheme.colorScheme.background
                Column(Modifier.widthIn(max = 560.dp).fillMaxWidth()
                    .drawWithContent {
                        drawContent()
                        if (scroll.canScrollForward) {
                            val start = (size.height - Spacing.section.toPx()).coerceAtLeast(0f)
                            drawRect(Brush.verticalGradient(
                                listOf(background.copy(alpha = 0f), background),
                                startY = start, endY = size.height
                            ))
                        }
                    }
                    .verticalScroll(scroll)
                    .padding(start = Spacing.panel, end = Spacing.panel, bottom = Spacing.section)) {
                    if (page == Destination.Home) HomeHeader(displayName, unread, { tick(); showingNotices = true }, choose)
                    else Row(Modifier.fillMaxWidth().padding(vertical = Spacing.inset),
                        verticalAlignment = Alignment.CenterVertically) {
                        RoundAction(stringResource(R.string.profile_settings), { choose(Destination.Profile) }) {
                            Glyph(Destination.Profile)
                        }
                        Spacer(Modifier.width(Spacing.inset))
                        Text(stringResource(page.label),
                            style = MaterialTheme.typography.headlineLarge)
                    }
                    Spacer(Modifier.height(Spacing.inset))
                    if (page == Destination.Home || page == Destination.Cards || page == Destination.AddCard) {
                        walletPanel(page, choose)
                    }
                    Spacer(Modifier.height(Spacing.section))
                    when (page) {
                        Destination.Home -> Unit
                        Destination.Shared -> walletPanel(page, choose)
                        Destination.Circles, Destination.AddCircle, Destination.Joined -> circlePanel(page)
                        Destination.Requests -> requestsPanel(InboxFilter.All)
                        Destination.Pending -> requestsPanel(InboxFilter.Pending)
                        Destination.Expired -> requestsPanel(InboxFilter.Expired)
                        else -> Unit
                    }
                }
            }
            NavigationDock(tab, choose, pending, compact) { searching = true }
        }
    }
    when {
        searching -> SearchSheet(choose) { searching = false }
        active == Destination.Profile -> ActionSheet(stringResource(R.string.profile_settings),
            stringResource(R.string.close), back) {
            profilePanel()
            IdentityPanel(identity, retryIdentity)
            MenuRow(Destination.Theme, mode.label(), choose)
            lockSetting()
            SignOutAction(onSignOut)
        }
        active == Destination.Theme -> ActionSheet(stringResource(R.string.theme),
            stringResource(R.string.close_theme), back) {
            Column(Modifier.selectableGroup()) {
                ThemeMode.entries.forEach { option ->
                    ChoiceRow(stringResource(option.label()), mode == option) {
                        if (mode != option) {
                            tick()
                            select(option)
                        }
                    }
                }
            }
            Spacer(Modifier.height(Spacing.panel))
            ActionButton(stringResource(R.string.done), back, Modifier.fillMaxWidth())
        }
    }
}

@Composable
internal fun SignOutAction(onSignOut: () -> Unit) {
    var confirming by remember { mutableStateOf(false) }
    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = .09f))
    TextButton(onClick = { confirming = true }, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.sign_out), color = MaterialTheme.colorScheme.error)
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.sign_out_title)) },
            text = { Text(stringResource(R.string.sign_out_body)) },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text(stringResource(android.R.string.cancel)) }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirming = false
                    onSignOut()
                }) {
                    Text(stringResource(R.string.sign_out), color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }
}

private fun ThemeMode.label() = when (this) {
    ThemeMode.SYSTEM -> R.string.system_mode
    ThemeMode.LIGHT -> R.string.light_mode
    ThemeMode.DARK -> R.string.dark_mode
}

@Composable
private fun MenuRow(item: Destination, detail: Int?, navigate: (Destination) -> Unit) {
    val presses = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Row(Modifier.fillMaxWidth().pressScale(presses)
        .clickable(presses, LocalIndication.current, role = Role.Button) { navigate(item) }
        .heightIn(min = 56.dp).padding(vertical = Spacing.inset),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.inset)) {
        Glyph(item)
        Column(Modifier.weight(1f)) {
            Text(stringResource(item.label), style = MaterialTheme.typography.bodyLarge)
            if (detail != null) Text(stringResource(detail), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("\u203A", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = .09f))
}

@Composable
private fun SearchSheet(navigate: (Destination) -> Unit, dismiss: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    ActionSheet(stringResource(R.string.search), stringResource(R.string.close), dismiss) {
        InputField(stringResource(R.string.search_hint), query, { query = it }, Modifier.fillMaxWidth())
        val labels = mutableMapOf<Destination, String>()
        for (item in Destination.entries) {
            labels[item] = stringResource(if (item == Destination.Profile) R.string.profile_settings else item.label)
        }
        val matches = matchingDestinations(query, labels)
        if (matches.isEmpty()) Text(stringResource(R.string.no_results), Modifier.padding(Spacing.inset))
        matches.forEach { MenuRow(it, null, navigate) }
    }
}

