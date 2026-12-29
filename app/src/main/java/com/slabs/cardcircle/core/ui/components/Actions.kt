package com.slabs.cardcircle.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.slabs.cardcircle.core.ui.theme.Controls
import com.slabs.cardcircle.core.ui.theme.Spacing

@Composable
internal fun Modifier.pressScale(source: MutableInteractionSource): Modifier {
    val pressed = source.collectIsPressedAsState().value
    val scale = animateFloatAsState(if (pressed) .96f else 1f,
        tween(if (pressed) 80 else 150), label = "Press")
    return graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

enum class ActionStyle { Primary, Secondary, Outlined }

@Composable
fun ActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ActionStyle = ActionStyle.Primary,
    enabled: Boolean = true
) {
    val palette = MaterialTheme.colorScheme
    val primary = style == ActionStyle.Primary
    val colors = when (style) {
        ActionStyle.Primary -> ButtonDefaults.buttonColors()
        ActionStyle.Secondary -> ButtonDefaults.buttonColors(palette.surfaceVariant, palette.onSurface)
        ActionStyle.Outlined -> ButtonDefaults.outlinedButtonColors()
    }
    val presses = remember { MutableInteractionSource() }
    Button(
        onClick = onClick,
        interactionSource = presses,
        enabled = enabled,
        modifier = modifier.pressScale(presses).width(IntrinsicSize.Max).heightIn(min = Controls.buttonHeight),
        shape = Controls.buttonShape,
        colors = colors,
        border = if (style == ActionStyle.Outlined) BorderStroke(
            1.dp, palette.outline.copy(alpha = if (enabled) 1f else .38f)
        ) else null,
        elevation = if (primary) ButtonDefaults.buttonElevation(Controls.buttonElevation) else null,
        contentPadding = PaddingValues(0.dp)
    ) {
        val highlight = if (primary && enabled) Modifier.drawWithCache {
            val sheen = Brush.verticalGradient(listOf(
                Color.White.copy(alpha = .21f), Color.Transparent, Color.Black.copy(alpha = .09f)
            ))
            onDrawBehind { drawRect(sheen) }
        } else Modifier
        Box(highlight.fillMaxWidth().defaultMinSize(minHeight = Controls.buttonHeight)
            .padding(horizontal = Spacing.section, vertical = Spacing.compact),
            contentAlignment = androidx.compose.ui.Alignment.Center
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun RoundAction(
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    val presses = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = presses,
        modifier = modifier.pressScale(presses).size(48.dp).semantics { contentDescription = description },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Box(contentAlignment = androidx.compose.ui.Alignment.Center) { icon() }
    }
}

