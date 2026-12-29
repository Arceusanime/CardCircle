package com.slabs.cardcircle.feature.wallet

import com.slabs.cardcircle.feature.access.*

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.slabs.cardcircle.feature.access.domain.AccessPolicy
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.layout
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.error.AppError
import com.slabs.cardcircle.core.ui.UiState
import com.slabs.cardcircle.core.ui.components.*
import com.slabs.cardcircle.core.ui.theme.Spacing
import com.slabs.cardcircle.feature.identity.CardCircleId
import com.slabs.cardcircle.navigation.Destination

private val Finish.label get() = when (this) {
    Finish.Graphite -> R.string.finish_graphite
    Finish.Platinum -> R.string.finish_platinum
    Finish.Gold -> R.string.finish_gold
    Finish.RoseGold -> R.string.finish_rose
    Finish.MidnightBlue -> R.string.finish_blue
}

private fun metal(dark: Boolean, low: Long, high: Long, mid: Long) =
    CardMetal(dark, listOf(Color(low), Color(high), Color(mid), Color(low), Color(high)))

internal val metals = mapOf(
    Finish.Graphite to metal(true, 0xFF181A1F, 0xFF535960, 0xFF34363C),
    Finish.Platinum to metal(false, 0xFFABB5C0, 0xFFF9FBFF, 0xFFD9E0E7),
    Finish.Gold to metal(false, 0xFFC99E4C, 0xFFFFEBB2, 0xFFEAC578),
    Finish.RoseGold to metal(false, 0xFFC88D80, 0xFFFFE5D6, 0xFFE5B2A3),
    Finish.MidnightBlue to metal(true, 0xFF08162F, 0xFF365579, 0xFF162D50)
)

@Composable
internal fun WalletPanel(owner: CardCircleId, page: Destination, model: WalletViewModel,
    access: AccessViewModel, history: AccessState,
    pending: Int?, verify: suspend () -> Boolean, verifyArchive: suspend () -> Boolean, retry: () -> Unit, navigate: (Destination) -> Unit, targetCircle: String?) {
    val observed by model.state.collectAsState()
    val state = observed.takeIf { it.owner == owner } ?: WalletState()
    val add = { model.reset(); navigate(Destination.AddCard) }
    when {
        page == Destination.AddCard && state.add == WalletWriteStatus.Saved -> {
            FloatingPanel(Modifier.fillMaxWidth()) {
                SectionHeading(stringResource(R.string.wallet_saved))
                Spacer(Modifier.height(Spacing.inset))
                ActionButton(stringResource(R.string.wallet_open), {
                    model.reset()
                    navigate(Destination.Cards)
                }, Modifier.fillMaxWidth())
            }
        }
        state.cards is UiState.Loading -> LoadingState(stringResource(R.string.wallet_loading))
        state.cards is UiState.Failure -> {
            Text(stringResource(if (state.cards.error == AppError.ACCESS_DENIED)
                R.string.wallet_denied else R.string.wallet_error))
            TextButton(onClick = retry) { Text(stringResource(R.string.identity_retry)) }
        }
        state.cards is UiState.Content -> {
            val cards = state.cards.value
            when {
                page == Destination.AddCard && (state.add == WalletWriteStatus.Limit || cards.size >= 10) ->
                    Text(stringResource(R.string.wallet_limit))
                page == Destination.Shared -> SharedCards(owner, cards, model, targetCircle, access, history)
                page == Destination.AddCard -> CardForm(state.add) { model.add(owner, it) }
                cards.isEmpty() -> FloatingPanel(Modifier.fillMaxWidth()) {
                    EmptyState(stringResource(R.string.wallet_empty), stringResource(R.string.wallet_intro))
                    Spacer(Modifier.height(Spacing.panel))
                    ActionButton(stringResource(R.string.add_card), add, Modifier.fillMaxWidth())
                }
                else -> {
                    if (page == Destination.Home) HomeDeck(cards, showDots = true) { navigate(Destination.Cards) }
                    else WalletStack(cards, model::update, { model.archive(it, verifyArchive) }) { model.reveal(it, verify) }

                }
            }
            if (page == Destination.Home) HomeSummary(owner, model, cards, pending, navigate)
        }
    }
}

@Composable
internal fun CardForm(status: WalletWriteStatus, original: WalletCard? = null, submit: (CardDraft) -> Unit) {
    var name by remember { mutableStateOf(original?.nickname.orEmpty()) }
    var finish by rememberSaveable { mutableStateOf(original?.finish ?: Finish.Graphite) }
    val view = LocalView.current
    val focus = LocalFocusManager.current
    var limit by remember(original?.id) {
        mutableStateOf(original?.limitPaise?.let { java.math.BigDecimal.valueOf(it, 2).toPlainString() }.orEmpty())
    }
    val entered = AccessPolicy.limitPaise(limit)
    val paise = entered?.takeIf { it >= (original?.reservedPaise ?: 0L) }
    val valid = validNickname(name)
    val busy = status == WalletWriteStatus.Saving
    Column(Modifier.fillMaxWidth().imePadding().then(if (original == null) glassPanel() else Modifier),
        verticalArrangement = Arrangement.spacedBy(if (original == null) 12.dp else Spacing.inset)) {
        Crossfade(finish, Modifier.align(Alignment.CenterHorizontally), tween(260), label = "Card finish") { style ->
            val title = if (valid) name.trim() else stringResource(R.string.wallet_preview)
            if (original == null) {
                GlassCardPreview(title, style, paise)
            } else {
                val label = stringResource(if (original.frozen) R.string.wallet_frozen else R.string.non_payable)
                DemoCardStack(DemoCardFace(title, label, original.ending), metal = metals.getValue(style))
            }
        }
        Text(stringResource(R.string.wallet_finish, stringResource(finish.label)),
            style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
            Finish.entries.forEach { option ->
                val label = stringResource(option.label)
                val ring = if (finish == option) MaterialTheme.colorScheme.onSurface else Color.Transparent
                Box(Modifier.size(48.dp).clip(CircleShape)
                    .selectable(finish == option, enabled = !busy, role = Role.RadioButton) {
                        finish = option
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    }.semantics { contentDescription = label }
                    .padding(2.dp).border(2.dp, ring, CircleShape).padding(5.dp)
                    .background(Brush.linearGradient(metals.getValue(option).colors), CircleShape))
            }
        }
        InputField(stringResource(R.string.card_nickname), name, { name = it }, Modifier.fillMaxWidth(),
            errorMessage = if (name.isNotEmpty() && !valid) stringResource(R.string.nickname_error) else null,
            enabled = !busy)
        OutlinedTextField(
            value = limit, onValueChange = { limit = it }, modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.demo_limit)) },
            singleLine = true, enabled = !busy, shape = MaterialTheme.shapes.large,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            isError = limit.isNotBlank() && paise == null,
            supportingText = { Text(stringResource(when {
                entered != null && paise == null -> R.string.limit_reserved
                limit.isNotBlank() && paise == null -> R.string.demo_limit_invalid
                else -> R.string.demo_limit_help
            })) }
        )
        Text(stringResource(R.string.wallet_disclaimer), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (status == WalletWriteStatus.Denied || status == WalletWriteStatus.Failed)
            Text(stringResource(if (status == WalletWriteStatus.Denied) R.string.wallet_denied else R.string.wallet_failed),
                color = MaterialTheme.colorScheme.error)
        if (busy) LoadingState(stringResource(if (original == null) R.string.wallet_creating else R.string.card_updating))
        else ActionButton(stringResource(if (original == null) R.string.wallet_create else R.string.save_card_changes), {
            focus.clearFocus()
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            paise?.let { submit(CardDraft(name.trim(), finish, it)) }
        }, Modifier.fillMaxWidth(), enabled = valid && paise != null &&
            (original == null || paise != original.limitPaise || name.trim() != original.nickname || finish != original.finish))
    }
}

@Composable
private fun WalletStack(cards: List<WalletCard>,
    update: suspend (WalletCard, CardChange) -> WalletWriteStatus,
    archive: suspend (WalletCard) -> ArchiveResult,
    reveal: suspend (WalletCard) -> GeneratedDemo?) {
    var selected by remember { mutableStateOf<String?>(null) }
    cards.firstOrNull { it.id == selected }?.let { card ->
        key(card.id) {
            CardReveal(card, metals.getValue(card.finish), update, archive, { reveal(card) }) { selected = null }
        }
    }
    LaunchedEffect(cards) {
        if (cards.none { it.id == selected }) selected = null
    }
    val view = LocalView.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    val toggle = {
        if (cards.size > 1) {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            expanded = !expanded
        }
    }
    // animateContentSize clips its bounds. Reserve shadow space inside the clip
    // and remove it from the measured height so the controls stay in place.
    val shadowRoom = 24.dp
    Box(Modifier.fillMaxWidth()
        .layout { measurable, constraints ->
            val inset = shadowRoom.roundToPx()
            val stack = measurable.measure(constraints)
            layout(stack.width, (stack.height - inset * 2).coerceAtLeast(0)) {
                stack.placeRelative(0, -inset)
            }
        }
        .animateContentSize(tween(340))
        .padding(vertical = shadowRoom), contentAlignment = Alignment.TopCenter) {
        if (!expanded && cards.size > 1) HomeDeck(cards, open = toggle)
        else Column(Modifier.widthIn(max = 360.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.inset)) {
            cards.asReversed().forEach { card ->
                key(card.id) {
                    val label = stringResource(if (card.frozen) R.string.wallet_frozen else R.string.non_payable)
                    val face = DemoCardFace(card.nickname, label, card.ending)
                    Box(Modifier.fillMaxWidth().clickable(onClickLabel = stringResource(R.string.manage_demo)) {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        selected = card.id
                    }) {
                        DemoCardStack(face, metal = metals.getValue(card.finish))
                    }
                }
            }
        }
    }
    if (cards.size > 1) TextButton(onClick = toggle) {
        Text(stringResource(if (expanded) R.string.wallet_collapse else R.string.wallet_show))
    }
}
