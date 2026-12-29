package com.slabs.cardcircle.feature.wallet

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.ui.components.*
import com.slabs.cardcircle.feature.identity.CardCircleId
import com.slabs.cardcircle.navigation.Destination
import com.slabs.cardcircle.navigation.Glyph
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import androidx.compose.ui.semantics.*
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch

internal fun <T> List<T>.deckAt(index: Int) = drop(index) + take(index)

private val cardStep = 16.dp
internal fun <T> List<T>.visibleDeck(index: Int) = deckAt(index).take(3)

internal fun fanDirection(drag: Offset, width: Float): Offset {
    val distance = drag.getDistance()
    if (distance < width * .14f || distance == 0f) return Offset.Zero
    return drag / distance
}

@Composable
internal fun HomeDeck(cards: List<WalletCard>, showDots: Boolean = false, open: () -> Unit) {
    key(cards.map { it.id }) {
        var index by remember { mutableIntStateOf(0) }
        var drag by remember { mutableStateOf(Offset.Zero) }
        var moving by remember { mutableStateOf(false) }
        var behind by remember { mutableStateOf(false) }
        var advance by remember { mutableFloatStateOf(0f) }
        var side by remember { mutableFloatStateOf(1f) }
        val view = LocalView.current
        val scope = rememberCoroutineScope()
        val density = LocalDensity.current
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            val deckWidth = minOf(maxWidth, 360.dp)
            val width = with(density) { deckWidth.toPx().coerceAtLeast(1f) }
            val step = with(density) { cardStep.toPx() }
            val stack = cards.visibleDeck(index)
            val top = step * stack.lastIndex

            fun settle(direction: Offset) {
                if (moving) return
                moving = true
                scope.launch {
                    val start = drag
                    try {
                        if (direction == Offset.Zero) {
                            animate(1f, 0f, animationSpec = tween(190)) { t, _ -> drag = start * t }
                        } else {
                            val exit = direction * width * .82f
                            animate(0f, 1f, animationSpec = tween(230)) { t, _ ->
                                drag = start + (exit - start) * t
                                advance = t
                            }
                            behind = true
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            animate(0f, 1f, animationSpec = tween(260)) { t, _ ->
                                drag = exit * (1f - t)
                                advance = 1f + t
                            }
                            index = (index + 1) % cards.size
                        }
                    } finally {
                        drag = Offset.Zero
                        advance = 0f
                        behind = false
                        moving = false
                    }
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val next = stringResource(R.string.home_next)
                Box(Modifier.width(deckWidth).semantics {
                    if (cards.size > 1 && !moving) customActions = listOf(CustomAccessibilityAction(next) {
                        side = 1f
                        settle(Offset(1f, 0f))
                        true
                    })
                }.clickable(enabled = !moving, onClick = open)
                    .padding(bottom = cardStep * stack.lastIndex)) {
                    for (i in stack.indices.reversed()) {
                        val card = if (i == 0 && behind) cards[(index + stack.size) % cards.size] else stack[i]
                        val label = stringResource(if (card.frozen) R.string.wallet_frozen else R.string.non_payable)
                        val gesture = if (i != 0 || cards.size < 2) Modifier else Modifier.pointerInput(width, index) {
                            detectDragGestures(
                                onDragStart = { start ->
                                    if (!moving) side = if (start.x < size.width / 2f) -1f else 1f
                                },
                                onDragEnd = { settle(fanDirection(drag, width)) },
                                onDragCancel = { if (drag != Offset.Zero) settle(Offset.Zero) }
                            ) { change, delta ->
                                if (!moving) {
                                    change.consume()
                                    val next = drag + delta
                                    drag = next / (next.getDistance() / (width * .76f)).coerceAtLeast(1f)
                                }
                            }
                        }
                        DemoCardStack(DemoCardFace(card.nickname, label, card.ending),
                            modifier = Modifier.zIndex(if (i == 0 && behind) -1f else 0f)
                                .offset(y = if (i == 0) cardStep * stack.lastIndex else 0.dp)
                                .then(gesture)
                                .graphicsLayer {
                                    val depth = if (i == 0) stack.lastIndex * (advance - 1f).coerceAtLeast(0f)
                                        else i - advance.coerceAtMost(1f)
                                    scaleX = 1f - .085f * depth
                                    if (i == 0) {
                                        val delta = drag
                                        val horizontal = delta.x / width
                                        val vertical = delta.y / width
                                        transformOrigin = TransformOrigin(if (behind) .5f else if (side > 0f) .06f else .94f, .92f)
                                        rotationZ = (vertical * side * 48f + horizontal * 24f).coerceIn(-42f, 42f)
                                        translationX = delta.x * .82f
                                        translationY = -top * (advance - 1f).coerceAtLeast(0f) + delta.y * .48f
                                    } else {
                                        translationY = top - step * (i - advance.coerceAtMost(1f))
                                    }
                                }, metal = metals.getValue(card.finish))
                    }
                }
                if (showDots && cards.size > 1) {
                    Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(cards.size) { position ->
                            val selected = position == index
                            val dotWidth by animateDpAsState(if (selected) 13.dp else 5.dp, label = "Card position")
                            Box(Modifier.size(dotWidth, 5.dp).background(
                                MaterialTheme.colorScheme.onSurface.copy(alpha = if (selected) 1f else .25f), CircleShape))
                        }
                    }
                }

            }
        }
    }
}

@Composable
internal fun HomeSummary(owner: CardCircleId, model: WalletViewModel, cards: List<WalletCard>,
    pending: Int?, navigate: (Destination) -> Unit) {
    val owned = confirmed { model.owned(owner) }
    val joined = confirmed { model.joined(owner) }
    Column(Modifier.fillMaxWidth().padding(top = 22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryTile(Destination.Cards, R.string.home_active, cards.count { !it.frozen }, navigate)
            SummaryTile(Destination.Cards, R.string.home_frozen, cards.count { it.frozen }, navigate)
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SummaryTile(Destination.Circles, R.string.circles,
                if (owned != null && joined != null) owned.size + joined.joined.size else null, navigate)
            SummaryTile(Destination.Requests, R.string.home_pending, pending, navigate)
        }
    }
}

@Composable
private fun RowScope.SummaryTile(page: Destination, title: Int, count: Int?, navigate: (Destination) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val highlight = page == Destination.Requests && (count ?: 0) > 0
    Surface(onClick = { navigate(if (highlight) Destination.Pending else page) },
        modifier = Modifier.weight(1f).fillMaxHeight(), shape = MaterialTheme.shapes.large,
        color = if (highlight) colors.surfaceVariant else colors.surface,
        border = BorderStroke(1.dp, colors.onSurface.copy(alpha = .09f))) {
        Row(Modifier.fillMaxWidth().heightIn(min = 86.dp).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(Modifier.padding(top = 2.dp)) {
                if (title == R.string.home_frozen) Snowflake() else Glyph(page)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(stringResource(title), style = MaterialTheme.typography.labelLarge)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(count?.toString() ?: "—", style = MaterialTheme.typography.titleLarge)
                    Text("›", color = colors.onSurfaceVariant, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}

@Composable
private fun Snowflake() {
    val tint = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.size(23.dp)) {
        val unit = size.width / 24f
        repeat(6) { arm ->
            rotate(60f * arm) {
                drawLine(tint, center, Offset(12 * unit, unit), 1.7f * unit)
                for (x in listOf(9, 15)) drawLine(tint, Offset(12 * unit, 7 * unit),
                    Offset(x * unit, 4 * unit), 1.7f * unit)
            }
        }
    }
}