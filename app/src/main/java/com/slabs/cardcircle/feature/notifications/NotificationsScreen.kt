package com.slabs.cardcircle.feature.notifications

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.ui.components.*
import com.slabs.cardcircle.core.ui.theme.Spacing
import java.text.DateFormat

private fun title(kind: String) = when (kind) {
    "access_pending" -> R.string.notice_access_pending
    "access_approved" -> R.string.notice_access_approved
    "access_cancelled" -> R.string.notice_access_cancelled
    "access_rejected" -> R.string.notice_access_rejected
    "access_revoked" -> R.string.notice_access_revoked
    "invited" -> R.string.notice_invited
    "accepted" -> R.string.notice_accepted
    "declined" -> R.string.notice_declined
    "cancelled" -> R.string.notice_cancelled
    "expired" -> R.string.notice_expired
    "left" -> R.string.notice_left
    "removed" -> R.string.notice_removed
    "revoked" -> R.string.notice_revoked
    "shared" -> R.string.notice_shared
    "unshared" -> R.string.notice_unshared
    else -> R.string.notifications
}

@Composable
internal fun NotificationsScreen(feed: Feed, back: () -> Unit, retry: () -> Unit,
    markAll: () -> Unit, open: (Notice) -> Unit) {
    BackHandler(onBack = back)
    val colors = MaterialTheme.colorScheme
    val date = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    Surface(Modifier.fillMaxSize(), color = colors.background) {
        Column(Modifier.safeDrawingPadding().padding(horizontal = Spacing.panel)) {
            Row(Modifier.fillMaxWidth().padding(vertical = Spacing.inset),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                RoundAction(stringResource(R.string.close), back) { Text("‹", style = MaterialTheme.typography.headlineMedium) }
                Text(stringResource(R.string.notifications), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                IconButton(enabled = feed.unread > 0 && !feed.marking, onClick = markAll) {
                    Icon(painterResource(R.drawable.ic_mark_read), stringResource(R.string.mark_all_read))
                }
            }
            if (feed.marking) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (feed.failed || feed.markFailed || feed.expiryFailed) {
                Text(stringResource(if (feed.markFailed) R.string.mark_failed else R.string.notice_failed))
                TextButton(onClick = retry) { Text(stringResource(R.string.identity_retry)) }
            }
            when {
                feed.loading -> LoadingState(stringResource(R.string.notice_loading))
                feed.items.isEmpty() && !feed.failed -> FloatingPanel(Modifier.fillMaxWidth()) {
                    EmptyState(stringResource(R.string.notice_empty), stringResource(R.string.notice_hint))
                }
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(feed.items, key = { it.id }) { notice ->
                        val status = stringResource(if (notice.unread) R.string.notice_unread else R.string.notice_read)
                        Surface(onClick = { open(notice) }, enabled = !feed.marking,
                            modifier = Modifier.fillMaxWidth().semantics { stateDescription = status },
                            shape = MaterialTheme.shapes.large,
                            color = if (notice.unread) colors.surfaceVariant else colors.surface) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (notice.unread) Box(Modifier.size(8.dp).background(colors.onSurface, CircleShape))
                                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                                    Text(stringResource(title(notice.kind)), style = MaterialTheme.typography.titleMedium,
                                        fontWeight = if (notice.unread) FontWeight.Bold else FontWeight.Normal)
                                    Text(notice.name, style = MaterialTheme.typography.bodyMedium)
                                    Text(date.format(notice.time.toDate()), color = colors.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall)
                                }
                                Text("›", style = MaterialTheme.typography.titleLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}
