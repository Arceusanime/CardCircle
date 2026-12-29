package com.slabs.cardcircle.feature.wallet

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.slabs.cardcircle.R
import java.math.BigDecimal

@Composable
internal fun glassPanel(): Modifier {
    val shape = RoundedCornerShape(30.dp)
    val colors = MaterialTheme.colorScheme
    return Modifier.clip(shape).background(colors.surface.copy(alpha = .85f))
        .background(Brush.linearGradient(listOf(Color(0x20F07958), Color(0x103F68AC), Color(0x24AD426D))))
        .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(.65f),
            colors.onSurface.copy(.10f), Color.White.copy(.28f))), shape)
        .padding(16.dp)
}

@Composable
internal fun GlassCardPreview(title: String, finish: Finish, paise: Long?) {
    val shape = RoundedCornerShape(24.dp)
    val metal = metals.getValue(finish)
    val ink = if (metal.dark) Color.White else Color.Black
    val highlight = metal.colors[1]
    Column(Modifier.fillMaxWidth().shadow(10.dp, shape).clip(shape)
        .background(Brush.linearGradient(metal.colors)).drawBehind {
            drawRect(Brush.radialGradient(listOf(highlight, highlight.copy(alpha = 0f)),
                Offset(0f, size.height), size.width * .64f))
            drawRect(Brush.radialGradient(listOf(Color.White.copy(.24f), Color.Transparent),
                Offset(size.width * .9f, 0f), size.width * .52f))
        }.border(1.dp, Color.White.copy(.45f), shape)
        .heightIn(min = 182.dp).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Box(Modifier.size(40.dp, 30.dp).clip(RoundedCornerShape(7.dp))
                .background(Brush.linearGradient(listOf(Color(0xFFFFE897), Color(0xFFDEA443))))
                .drawBehind {
                    val seam = Color.Black.copy(.35f)
                    drawLine(seam, Offset(center.x, 0f), Offset(center.x, size.height), 1.dp.toPx())
                    drawLine(seam, Offset(0f, center.y), Offset(size.width, center.y), 1.dp.toPx())
                })
            Text(stringResource(R.string.demo), color = ink, style = MaterialTheme.typography.labelMedium)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            repeat(4) {
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    repeat(4) { Spacer(Modifier.size(5.dp).background(ink, RoundedCornerShape(50))) }
                }
            }
        }
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            PreviewValue(ink, stringResource(R.string.card_nickname), title)
            PreviewValue(ink, stringResource(R.string.demo_limit), paise?.let {
                BigDecimal.valueOf(it, 2).stripTrailingZeros().toPlainString()
            } ?: "\u2014")
        }
    }
}

@Composable
private fun PreviewValue(ink: Color, label: String, value: String) {
    Column {
        Text(label, color = ink.copy(.9f), style = MaterialTheme.typography.labelSmall)
        Text(value, color = ink, style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}