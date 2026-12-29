package com.slabs.cardcircle.core.ui.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import com.slabs.cardcircle.core.ui.theme.Controls
import com.slabs.cardcircle.core.ui.theme.Spacing

@Composable
fun SectionHeading(title: String, modifier: Modifier = Modifier) {
    Text(title, modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
}

@Composable
fun FloatingPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        shadowElevation = Controls.dialogElevation,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(Modifier.padding(Spacing.panel), content = content)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionSheet(
    title: String,
    closeLabel: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = state,
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = Color.Black.copy(alpha = .42f),
        dragHandle = null,
        shape = androidx.compose.ui.graphics.RectangleShape
    ) {
        FloatingPanel(Modifier.padding(Spacing.inset).fillMaxWidth()) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionHeading(title, Modifier.weight(1f))
                    val tint = MaterialTheme.colorScheme.onSurface
                    RoundAction(closeLabel, {
                        scope.launch {
                            state.hide()
                            if (!state.isVisible) onDismiss()
                        }
                    }) {
                        Canvas(Modifier.size(16.dp)) {
                            val a = size.width * .12f
                            val b = size.width - a
                            drawLine(tint, androidx.compose.ui.geometry.Offset(a, a),
                                androidx.compose.ui.geometry.Offset(b, b), 2.dp.toPx())
                            drawLine(tint, androidx.compose.ui.geometry.Offset(a, b),
                                androidx.compose.ui.geometry.Offset(b, a), 2.dp.toPx())
                        }
                    }
                }
                Spacer(Modifier.height(Spacing.inset))
                content()
            }
        }
    }
}

@Composable
fun ChoiceRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
            .background(if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent)
            .selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .heightIn(min = Controls.rowHeight)
            .padding(horizontal = Spacing.inset, vertical = Spacing.compact),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        RadioButton(selected, onClick = null)
    }
}

@Composable
fun InputField(
    label: String, value: String, onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier, errorMessage: String? = null, enabled: Boolean = true
) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange,
        modifier = modifier.semantics { if (errorMessage != null) error(errorMessage) },
        label = { Text(label) }, enabled = enabled, singleLine = true,
        isError = errorMessage != null, shape = MaterialTheme.shapes.large,
        supportingText = if (errorMessage == null) null else { @Composable { Text(errorMessage) } }
    )
}

@Composable
fun LoadingState(label: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.inset)) {
        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
        Text(label, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
}

@Composable
fun EmptyState(title: String, message: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.compact)) {
        SectionHeading(title)
        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}


