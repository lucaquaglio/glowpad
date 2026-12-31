package com.lucaquaglio.glowpad.feature.pairing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lucaquaglio.glowpad.core.designsystem.component.PrimaryButton
import com.lucaquaglio.glowpad.core.designsystem.component.SelectableTile
import com.lucaquaglio.glowpad.core.designsystem.component.TextKey
import com.lucaquaglio.glowpad.core.designsystem.theme.GlowpadColors
import com.lucaquaglio.glowpad.core.model.PairedTv

private const val MAX_NAME_LENGTH = 40

/** What the user can do with the paired TVs. */
class TvsActions(
    val onSelect: (PairedTv) -> Unit,
    val onRename: (PairedTv, String) -> Unit,
    val onPairAgain: (PairedTv) -> Unit,
    val onForget: (PairedTv) -> Unit,
    val onAdd: () -> Unit,
)

/** The paired TVs: switch, rename, pair again, forget, add. [onNoneLeft] is called once the last one is gone. */
@Composable
fun TvsScreen(
    onAdd: () -> Unit,
    onPairAgain: (PairedTv) -> Unit,
    onNoneLeft: () -> Unit,
    viewModel: TvsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val noneLeft = state?.tvs?.isEmpty() == true
    LaunchedEffect(noneLeft) { if (noneLeft) onNoneLeft() }
    state?.let {
        TvsContent(it, TvsActions(viewModel::select, viewModel::rename, onPairAgain, viewModel::forget, onAdd))
    }
}

@Composable
internal fun TvsContent(state: TvsState, actions: TvsActions, modifier: Modifier = Modifier) {
    // By id: an open dialog survives a rotation, and stays with its TV if that one is found at another address.
    var renaming by rememberSaveable { mutableStateOf<String?>(null) }
    var forgetting by rememberSaveable { mutableStateOf<String?>(null) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Text(
            text = stringResource(R.string.tvs_title),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )
        if (state.failed) {
            Text(
                text = stringResource(R.string.tvs_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(24.dp)) {
            state.tvs.forEach { tv ->
                TvCard(
                    tv = tv,
                    current = tv.id == state.currentId,
                    actions = actions,
                    onRename = { renaming = tv.id },
                    onForget = { forgetting = tv.id },
                )
            }
        }
        PrimaryButton(stringResource(R.string.tvs_add), actions.onAdd)
        PrivacyPolicyLink(Modifier.align(Alignment.CenterHorizontally))
    }
    state.tvs.find { it.id == renaming }?.let { tv ->
        RenameDialog(tv, onRename = { actions.onRename(tv, it) }, onClose = { renaming = null })
    }
    state.tvs.find { it.id == forgetting }?.let { tv ->
        ForgetDialog(tv, onForget = { actions.onForget(tv) }, onClose = { forgetting = null })
    }
}

@Composable
private fun TvCard(tv: PairedTv, current: Boolean, actions: TvsActions, onRename: () -> Unit, onForget: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SelectableTile(
            selected = current,
            onClick = { actions.onSelect(tv) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
        ) {
            Row(
                modifier = Modifier.padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(tv.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = tv.host,
                        style = MaterialTheme.typography.bodySmall,
                        color = GlowpadColors.TextMuted,
                    )
                }
                if (current) {
                    Text(
                        text = stringResource(R.string.tvs_in_use),
                        style = MaterialTheme.typography.bodySmall,
                        color = GlowpadColors.Accent,
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val keys = listOf(
                stringResource(R.string.tvs_rename) to onRename,
                stringResource(R.string.tvs_pair_again) to { actions.onPairAgain(tv) },
                stringResource(R.string.tvs_forget) to onForget,
            )
            keys.forEach { (label, action) ->
                // TalkBack names the TV too: each one has the same three keys.
                val description = stringResource(R.string.tvs_action_description, label, tv.name)
                TextKey(
                    label = label,
                    onClick = action,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = description },
                )
            }
        }
    }
}

@Composable
private fun RenameDialog(tv: PairedTv, onRename: (String) -> Unit, onClose: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(tv.name) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.tvs_rename_title)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(MAX_NAME_LENGTH) },
                label = { Text(stringResource(R.string.tvs_name_label)) },
                singleLine = true,
                modifier = Modifier.testTag("tvName"),
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onRename(name)
                    onClose()
                },
                enabled = name.isNotBlank(),
            ) { Text(stringResource(R.string.tvs_save)) }
        },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.tvs_cancel)) } },
    )
}

@Composable
private fun ForgetDialog(tv: PairedTv, onForget: () -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.tvs_forget_title, tv.name)) },
        text = { Text(stringResource(R.string.tvs_forget_body)) },
        confirmButton = {
            TextButton(
                onClick = {
                    onForget()
                    onClose()
                },
            ) { Text(stringResource(R.string.tvs_forget_confirm), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClose) { Text(stringResource(R.string.tvs_cancel)) } },
    )
}
