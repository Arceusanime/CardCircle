package com.slabs.cardcircle.core.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.ui.theme.Spacing

internal data class CardMetal(val dark: Boolean, val colors: List<Color>)

@Composable
internal fun DemoCardStack(face: DemoCardFace, modifier: Modifier = Modifier, metal: CardMetal? = null) {
    val dark = metal?.dark ?: (MaterialTheme.colorScheme.background.luminance() < .5f)
    val shape = MaterialTheme.shapes.large
    val ink = if (dark) Color.White else Color(0xFF191B20)
    val description = stringResource(R.string.demo_description, face.issuer, face.network,
        face.ending?.let { stringResource(R.string.ending, it.toCharArray().joinToString(" ")) }
            ?: stringResource(R.string.masked))
    Box(modifier.widthIn(max = 360.dp).fillMaxWidth().padding(horizontal = Spacing.compact)
        .clearAndSetSemantics { contentDescription = description }, contentAlignment = Alignment.TopCenter) {
        if (metal == null) {
        Box(Modifier.fillMaxWidth(.81f).height(64.dp).clip(shape)
            .background(Brush.horizontalGradient(listOf(Color.Gray, Color.LightGray, Color.Gray))))
        Box(Modifier.padding(top = 13.dp).fillMaxWidth(.91f).height(64.dp).shadow(4.dp, shape)
            .background(Brush.horizontalGradient(if (dark) listOf(Color.LightGray, Color.White, Color.Gray)
                else listOf(Color(0xFF222429), Color(0xFF53565E), Color(0xFF101114)))))
        }
        Box(Modifier.padding(top = if (metal == null) 28.dp else 0.dp).fillMaxWidth().shadow(9.dp, shape)
            .clip(shape).border(1.dp, Color.White.copy(alpha = .34f), shape)) {
            MetalFinish(dark, Modifier.matchParentSize(), metal)
            Box(Modifier.fillMaxWidth().aspectRatio(1.586f))
            Column(Modifier.align(Alignment.Center).fillMaxWidth().padding(Spacing.panel)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(face.issuer, Modifier.weight(1f), color = ink, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(painterResource(R.drawable.cardcircle_mark), contentDescription = null,
                        modifier = Modifier.size(28.dp), tint = ink)
                }
                Spacer(Modifier.height(Spacing.inset))
                Chip()
                Spacer(Modifier.height(Spacing.inset))
                Text(face.maskedNumber, color = ink, fontFamily = FontFamily.Monospace,
                    fontSize = 16.sp, letterSpacing = 1.sp)
                Spacer(Modifier.height(Spacing.compact))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.demo), color = ink, fontSize = 11.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Spacer(Modifier.width(Spacing.compact))
                    Text(face.network, Modifier.weight(1f), color = ink,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun MetalFinish(dark: Boolean, modifier: Modifier, finish: CardMetal?) {
    val colors = finish?.colors ?: if (dark) listOf(Color(0xFF11141A), Color(0xFF464951), Color(0xFF20232B),
        Color(0xFF111216), Color(0xFF383E49)) else listOf(Color(0xFFAEB4BE), Color(0xFFF8FAFE),
        Color(0xFFCCD1D9), Color(0xFFEFF0F3), Color(0xFFB1B7C1))
    val etch = if (dark) Color.White else Color(0xFF242A35)
    Spacer(modifier.drawWithCache {
        val metal = Brush.linearGradient(colors, Offset.Zero, Offset(size.width, size.height * .6f))
        val stroke = Stroke(.55.dp.toPx())
        val origin = Offset(size.width * .88f, size.height * .41f)
        onDrawBehind {
            drawRect(metal)
            repeat(37) { i ->
                val radius = size.width * (.105f + .008f * i)
                drawCircle(etch.copy(alpha = .18f - .0038f * i), radius,
                    origin + Offset(0f, i * size.height * .003f), style = stroke)
            }
            for (y in 0 until size.height.toInt() step 3) {
                drawLine(etch.copy(alpha = .025f), Offset(0f, y.toFloat()), Offset(size.width, y.toFloat()))
            }
        }
    })
}

@Composable
private fun Chip() {
    Canvas(Modifier.size(40.dp, 30.dp)) {
        val edge = Color(0xFF777065)
        val corners = CornerRadius(5.dp.toPx())
        drawRoundRect(Brush.linearGradient(listOf(Color(0xFFA79B83), Color(0xFFFFF8DE),
            Color(0xFFBEB29A), Color(0xFFE9DFC6))), cornerRadius = corners)
        val stroke = Stroke(.7.dp.toPx())
        drawRoundRect(edge, cornerRadius = corners, style = stroke)
        for (x in listOf(.32f, .68f)) {
            drawLine(edge, Offset(size.width*x, 0f), Offset(size.width*x, size.height), stroke.width)
        }
        for (y in listOf(size.height / 3f, 2f * size.height / 3f)) {
            drawLine(edge, Offset(0f, y), Offset(size.width*.32f, y), stroke.width)
            drawLine(edge, Offset(size.width*.68f, y), Offset(size.width, y), stroke.width)
        }
    }
}
