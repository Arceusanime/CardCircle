package com.slabs.cardcircle.feature.circles

import com.slabs.cardcircle.feature.profile.participantName

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import com.slabs.cardcircle.R
import com.slabs.cardcircle.core.ui.components.*
import com.slabs.cardcircle.core.ui.theme.Spacing
import com.slabs.cardcircle.feature.identity.CardCircleId

internal data class CircleDetails(val id: String, val creator: String, val slot: String, val draft: CircleDraft)
internal enum class DetailIssue { Duplicate, Failed }
internal data class DetailState(
    val user: CardCircleId, val id: String, val circle: CircleDetails? = null,
    val management: Management? = null, val completed: CircleChange? = null,
    val saving: Boolean = false, val saved: Boolean = false, val error: DetailIssue? = null
)

@Composable
internal fun CircleDetailSheet(state: DetailState, model: CircleViewModel) {
    val circle = state.circle
    ActionSheet(stringResource(R.string.circle_details), stringResource(R.string.close), model::dismissDetails) {
        if (state.completed != null) {
            Text(stringResource(state.completed.success()))
            Spacer(Modifier.height(Spacing.inset))
            ActionButton(stringResource(R.string.done), model::dismissDetails)
            return@ActionSheet
        }
        if (circle == null) {
            if (state.error == null) LoadingState(stringResource(R.string.loading_circles))
            else {
                Text(stringResource(R.string.details_failed))
                TextButton(onClick = { model.openDetails(state.user, state.id) }) {
                    Text(stringResource(R.string.identity_retry))
                }
            }
            return@ActionSheet
        }
        key(circle.id, circle.draft) {
            val owner = state.user.value == circle.creator
            var editing by rememberSaveable { mutableStateOf(false) }
            Column(Modifier.imePadding(), verticalArrangement = Arrangement.spacedBy(Spacing.compact)) {
                if (editing && owner) {
                    EditCircle(circle.draft, state, model::saveDetails) { editing = false }
                } else {
                    val symbol = CircleIcon.entries.find { it.key == circle.draft.iconKey }?.symbol.orEmpty()
                    Text("$symbol  ${circle.draft.name}", style = MaterialTheme.typography.titleLarge)
                    if (circle.draft.description.isNotEmpty()) Text(circle.draft.description)
                    Text(stringResource(R.string.circle_creator_id, participantName(circle.id, circle.creator)))
                    if (state.saved) Text(stringResource(R.string.details_saved))
                    if (owner) TextButton(enabled = !state.saving, onClick = { editing = true }) {
                        Text(stringResource(R.string.edit_circle))
                    }
                    ManagementPanel(circle, state, model)
                }
            }
        }
    }
}

@Composable
private fun EditCircle(old: CircleDraft, state: DetailState, save: (CircleDraft) -> Unit, cancel: () -> Unit) {
    val view = LocalView.current
    var name by rememberSaveable { mutableStateOf(old.name) }
    var description by rememberSaveable { mutableStateOf(old.description) }
    var icon by rememberSaveable { mutableStateOf(CircleIcon.entries.firstOrNull { it.key == old.iconKey }) }
    InputField(stringResource(R.string.circle_name), name, { name = it }, Modifier.fillMaxWidth(),
        enabled = !state.saving)
    InputField(stringResource(R.string.circle_description), description, { description = it },
        Modifier.fillMaxWidth(), enabled = !state.saving)
    IconPicker(icon ?: CircleIcon.Home, state.saving) { icon = it }
    if (state.error != null) Text(stringResource(if (state.error == DetailIssue.Duplicate)
        R.string.duplicate_circle else R.string.details_failed), color = MaterialTheme.colorScheme.error)
    val draft = if (name.isNotBlank() && name.none { it.isISOControl() })
        CircleDraft(name.trim(), description.trim(), icon?.key ?: old.iconKey) else null
    if (state.saving) LoadingState(stringResource(R.string.circle_updating))
    else {
        ActionButton(stringResource(R.string.save_name), {
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            draft?.let(save)
        }, Modifier.fillMaxWidth(), enabled = draft != null && draft != old)
        TextButton(onClick = cancel) { Text(stringResource(R.string.cancel_edit)) }
    }
}
