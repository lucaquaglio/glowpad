package com.lucaquaglio.glowpad.feature.sources

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lucaquaglio.glowpad.core.data.remote.TvInput
import com.lucaquaglio.glowpad.core.designsystem.component.SelectableTile
import com.lucaquaglio.glowpad.core.designsystem.component.TextKey
import com.lucaquaglio.glowpad.core.designsystem.theme.GlowpadColors

/**
 * The Sources tab: the TV's inputs and apps. Goes below the header and the mini TV. Without [onInstall] it
 * doesn't offer to install an app.
 */
@Composable
fun SourcesControls(
    state: SourcesState,
    enabled: Boolean,
    accent: Color,
    onInstall: (() -> Unit)?,
    viewModel: SourcesViewModel,
) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(viewModel, haptics) {
        viewModel.failures.collect { haptics.performHapticFeedback(HapticFeedbackType.Reject) }
    }
    SourcesContent(
        state = state,
        enabled = enabled,
        accent = accent,
        onInput = {
            haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
            viewModel.select(it)
        },
        onList = {
            haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
            viewModel.showList()
        },
        onApp = {
            haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
            viewModel.open(it)
        },
        onInstall = onInstall,
    )
}

@Composable
internal fun SourcesContent(
    state: SourcesState,
    enabled: Boolean,
    accent: Color,
    onInput: (TvInput) -> Unit,
    onList: () -> Unit,
    onApp: (SourceApp) -> Unit,
    onInstall: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.failed) {
            Text(
                text = stringResource(R.string.sources_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Text(
            text = stringResource(R.string.sources_inputs),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.semantics { heading() },
        )
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            TvInput.entries.chunked(COLUMNS).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { input ->
                        InputTile(
                            input = input,
                            selected = enabled && input == state.active,
                            enabled = enabled,
                            accent = accent,
                            onClick = { onInput(input) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        TextKey(
            label = stringResource(R.string.sources_list),
            onClick = onList,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        )
        AppsGrid(state.apps, enabled, accent, onApp)
        if (onInstall != null) {
            TextKey(
                label = stringResource(R.string.sources_install),
                onClick = onInstall,
                // Also while the remote isn't connected: installing takes another way to the TV.
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            )
        }
    }
}

private const val COLUMNS = 3

@Composable
private fun InputTile(
    input: TvInput,
    selected: Boolean,
    enabled: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SelectableTile(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        accent = accent,
        horizontalPadding = 8.dp,
        contentAlignment = Alignment.Center,
        modifier = modifier.heightIn(min = 64.dp),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(input.label()),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            input.hint()?.let {
                Text(
                    text = stringResource(it),
                    style = MaterialTheme.typography.bodySmall,
                    color = GlowpadColors.TextMuted,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@StringRes
private fun TvInput.label(): Int = when (this) {
    TvInput.Tv -> R.string.sources_tv
    TvInput.Hdmi1 -> R.string.sources_hdmi_1
    TvInput.Hdmi2 -> R.string.sources_hdmi_2
    TvInput.Hdmi3 -> R.string.sources_hdmi_3
    TvInput.Hdmi4 -> R.string.sources_hdmi_4
    TvInput.Usb -> R.string.sources_usb
}

@StringRes
private fun TvInput.hint(): Int? = when (this) {
    TvInput.Tv -> R.string.sources_tv_hint
    TvInput.Usb -> R.string.sources_usb_hint
    else -> null
}
