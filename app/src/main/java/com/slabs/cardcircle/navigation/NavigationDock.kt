package com.slabs.cardcircle.navigation

import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.unit.lerp
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.ui.theme.Spacing

@Composable
internal fun NavigationDock(active: Destination, navigate: (Destination) -> Unit, pending: Int, compact: Boolean, search: () -> Unit) {
    val section = active.section
    val home = section == Destination.Home
    val colors = MaterialTheme.colorScheme
    val collapse by animateFloatAsState(if (compact) 1f else 0f, tween(290), label = "Dock collapse")
    val split by animateFloatAsState(if (home) 0f else 1f, tween(340), label = "Split Home")
    val diameter = lerp(58.dp, 48.dp, collapse)
    val height = lerp(lerp(68.dp, 56.dp, collapse), diameter, split)
    val rim = lerp(5.dp, 4.dp, collapse)
    val innerHeight = diameter
    // Keep the content viewport constant so collapsing cannot change the scroll range.
    BoxWithConstraints(Modifier.widthIn(max = 560.dp).fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = Spacing.inset).height(68.dp),
        contentAlignment = Alignment.BottomCenter) {
        val dockWidth = lerp(maxWidth, minOf(maxWidth, 280.dp), collapse)
        Row(Modifier.width(dockWidth),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BoxWithConstraints(Modifier.weight(1f).height(height).selectableGroup()) {
                val homeWidth = innerHeight
                val detached = homeWidth + 8.dp
                val start = detached * split
                val inset = rim * (1f - split)
                val lift = 7.dp * split
                Surface(Modifier.fillMaxSize().padding(start = start), shape = CircleShape, shadowElevation = 7.dp) {}
                Surface(Modifier.align(Alignment.CenterStart).padding(start = inset).size(homeWidth),
                    color = if (home) colors.surfaceVariant else colors.surface,
                    shape = CircleShape, shadowElevation = lift) {
                    DockItem(Destination.Home, home, home && !compact, 0, navigate, Modifier.fillMaxSize())
                }
                val leading = lerp(homeWidth, detached, split) + rim
                val width = (maxWidth - leading - rim) / 3
                val labels = !compact && width >= 54.dp * LocalDensity.current.fontScale
                Box(Modifier.fillMaxSize().padding(start = leading, end = rim, top = rim, bottom = rim)) {
                    val selected = section.options.indexOf(active)
                    val highlight by animateFloatAsState(selected.coerceAtLeast(0).toFloat(), tween(290), label = "Dock selection")
                    if (!home) Box(Modifier.offset(x = width * highlight).width(width).fillMaxHeight()
                        .background(colors.surfaceVariant, CircleShape))
                    AnimatedContent(section, transitionSpec = {
                        val root = if (targetState == Destination.Home) initialState else targetState
                        val pivot = TransformOrigin((Destination.tabs.indexOf(root) - .5f) / 3f, .5f)
                        (scaleIn(tween(350), initialScale = .24f, transformOrigin = pivot) + fadeIn(tween(210, 55)))
                            .togetherWith(scaleOut(tween(200), targetScale = .42f, transformOrigin = pivot) + fadeOut(tween(135)))
                    }, label = "Section actions") { group ->
                        Row(Modifier.fillMaxSize()) {
                            group.options.forEach { item ->
                                val badge = if ((group == Destination.Home && item == Destination.Requests) ||
                                    item == Destination.Pending) pending else 0
                                DockItem(item, active == item, labels, badge, navigate,
                                    Modifier.weight(1f).fillMaxHeight(), enabled = section == group)
                            }
                        }
                    }
                }
            }
            val searchLabel = stringResource(R.string.search)
            Surface(onClick = search, modifier = Modifier.size(diameter).semantics {
                contentDescription = searchLabel
                role = Role.Button
            }, shape = CircleShape, shadowElevation = 7.dp) {
                Box(contentAlignment = Alignment.Center) { Glyph(null, colors.onSurface) }
            }
        }
    }
}

@Composable
private fun DockItem(item: Destination, selected: Boolean, labels: Boolean, count: Int,
    navigate: (Destination) -> Unit, modifier: Modifier, enabled: Boolean = true) {
    val label = stringResource(item.label)
    val tint = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    val badgeLabel = if (count > 0) stringResource(R.string.invitation_count, count) else null
    Column(modifier.clip(CircleShape).selectable(selected, enabled = enabled, role = Role.Tab) { navigate(item) }
        .semantics {
            if (!labels || item == Destination.Joined) contentDescription = label
            if (badgeLabel != null) stateDescription = badgeLabel
        }, horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
        if (count > 0) BadgedBox(badge = {
            Badge { Text(if (count > 99) "99+" else count.toString()) }
        }) { Glyph(item, tint) } else Glyph(item, tint)
        AnimatedVisibility(labels,
            enter = fadeIn(tween(150, 80)) + expandVertically(tween(210)),
            exit = fadeOut(tween(100)) + shrinkVertically(tween(175))) {
            Text(if (item == Destination.Joined) stringResource(R.string.joined_short) else label,
                color = tint, style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp, lineHeight = 13.sp, maxLines = 1)
        }
    }
}

// Paths are expressed on a 24-unit grid. A null destination denotes search.
@Composable
internal fun Glyph(item: Destination?, tint: Color = MaterialTheme.colorScheme.onSurface) {
    Canvas(Modifier.size(23.dp)) {
        scale(size.width / 24f, pivot = Offset.Zero) {
            val stroke = Stroke(1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            fun line(x: Float, y: Float, endX: Float, endY: Float) =
                drawLine(tint, Offset(x, y), Offset(endX, endY), stroke.width, StrokeCap.Round)
            when (item) {
                Destination.Home -> drawPath(Path().apply {
                    moveTo(3f,10f); lineTo(12f,3f); lineTo(21f,10f); lineTo(21f,21f)
                    lineTo(15f,21f); lineTo(15f,14f); lineTo(9f,14f); lineTo(9f,21f)
                    lineTo(3f,21f); close()
                }, tint, style = stroke)
                Destination.Cards -> {
                    drawRoundRect(tint, Offset(2f,5f), Size(20f,14f), CornerRadius(3f), stroke)
                    line(3f,10f,21f,10f); line(6f,15f,10f,15f)
                }
                Destination.Circles -> for (x in listOf(8.5f,15.5f)) {
                    drawCircle(tint, 6.5f, Offset(x,12f), style = stroke)
                }
                Destination.Requests -> {
                    line(3f,8f,20f,8f); line(16f,4f,20f,8f); line(16f,12f,20f,8f)
                    line(21f,16f,4f,16f); line(4f,16f,8f,12f); line(4f,16f,8f,20f)
                }
                Destination.AddCard, Destination.AddCircle -> {
                    drawCircle(tint, 9f, Offset(12f,12f), style = stroke)
                    line(8f,12f,16f,12f)
                    line(12f,8f,12f,16f)
                }
                Destination.Joined -> {
                    drawCircle(tint, 9f, Offset(12f,12f), style = stroke)
                    line(7f,12f,10.5f,15.5f)
                    line(10.5f,15.5f,17f,9f)
                }
                Destination.Shared -> {
                    for (point in listOf(Offset(5f,12f), Offset(18f,5f), Offset(18f,19f)))
                        drawCircle(tint, 2.6f, point, style = stroke)
                    line(7f,11f,15.5f,6f)
                    line(7f,13f,15.5f,18f)
                }
                Destination.Pending -> {
                    drawCircle(tint, 9f, Offset(12f,12f), style = stroke)
                    line(12f,6f,12f,12f)
                    line(12f,12f,16f,14f)
                }
                Destination.Expired -> {
                    line(5f,3f,19f,3f)
                    line(5f,21f,19f,21f)
                    line(7f,4f,7f,8f)
                    line(17f,4f,17f,8f)
                    line(7f,8f,17f,16f)
                    line(17f,8f,7f,16f)
                    line(7f,16f,7f,20f)
                    line(17f,16f,17f,20f)
                }
                Destination.Profile -> {
                    drawCircle(tint,4.5f,Offset(12f,7f))
                    drawPath(Path().apply {
                        moveTo(3f,20f); cubicTo(3f,11f,21f,11f,21f,20f)
                        quadraticTo(12f,24f,3f,20f)
                    }, tint)
                }
                Destination.Theme -> {
                    drawCircle(tint,9f,Offset(12f,12f), style = stroke)
                    drawArc(tint,90f,180f,true,Offset(3f,3f),Size(18f,18f))
                }
                null -> {
                    drawCircle(tint,7f,Offset(10f,10f), style = stroke)
                    line(15f,15f,21f,21f)
                }
            }
        }
    }
}
