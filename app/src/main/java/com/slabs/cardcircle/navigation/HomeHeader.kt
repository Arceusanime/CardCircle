package com.slabs.cardcircle.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.ui.components.*

@Composable
internal fun HomeHeader(name: String?, unread: Int, notifications: () -> Unit, choose: (Destination) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(painterResource(R.drawable.cardcircle_mark), null, Modifier.size(32.dp))
        Text(stringResource(R.string.app_name), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box {
            RoundAction(stringResource(R.string.home_bell, unread), notifications) {
                Icon(painterResource(R.drawable.ic_home_bell), null, Modifier.size(23.dp))
            }
            if (unread > 0) Box(Modifier.align(Alignment.TopEnd).offset((-2).dp, 2.dp)
                .size(10.dp).background(colors.onSurface, CircleShape))
        }
        RoundAction(stringResource(R.string.profile_settings), { choose(Destination.Profile) }) {
            Glyph(Destination.Profile)
        }
    }
    Spacer(Modifier.height(10.dp))
    Text(buildAnnotatedString {
        withStyle(SpanStyle(color = colors.onSurfaceVariant)) { append(stringResource(R.string.home_hey)) }
        if (!name.isNullOrBlank()) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
            append(" " + name.trim())
        }
        append(" 👋")
    }, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Spacer(Modifier.height(5.dp))
    Text(stringResource(R.string.home_intro), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    Spacer(Modifier.height(10.dp))
}
