package com.lucaquaglio.telecomando.feature.ambilight

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lucaquaglio.telecomando.core.data.ambilight.AmbilightMode
import com.lucaquaglio.telecomando.core.data.ambilight.AmbilightRepository
import com.lucaquaglio.telecomando.core.designsystem.component.RemoteKey
import com.lucaquaglio.telecomando.core.designsystem.component.SelectableTile
import com.lucaquaglio.telecomando.core.designsystem.icon.TelecomandoIcons
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoColors
import com.lucaquaglio.telecomando.core.network.ambilight.TvColor

/** The Ambilight tab: the modes, the fixed colors and the brightness. Goes below the header and the mini TV. */
@Composable
fun AmbilightControls(state: AmbilightState, enabled: Boolean, viewModel: AmbilightViewModel) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(viewModel, haptics) {
        viewModel.failures.collect { haptics.performHapticFeedback(HapticFeedbackType.Reject) }
    }
    AmbilightContent(
        state = state,
        enabled = enabled,
        onMode = {
            haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
            viewModel.setMode(it)
        },
        onBrightnessStep = {
            haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
            viewModel.stepBrightness(it)
        },
    )
}

@Composable
internal fun AmbilightContent(
    state: AmbilightState,
    enabled: Boolean,
    onMode: (AmbilightMode) -> Unit,
    onBrightnessStep: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val fixed = (state.mode as? AmbilightMode.FixedColor)?.color
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        if (state.failed) {
            Text(
                text = stringResource(R.string.ambilight_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            modeOptions(fixed ?: Swatch.Orange.tvColor).forEach { option ->
                ModeTile(
                    option = option,
                    selected = option.mode == state.mode,
                    enabled = enabled,
                    onClick = { onMode(option.mode) },
                )
            }
        }
        Swatches(selected = fixed, enabled = enabled, onPick = { onMode(AmbilightMode.FixedColor(it)) })
        Brightness(state.brightness, enabled, onBrightnessStep)
    }
}

private class ModeOption(
    val mode: AmbilightMode,
    @param:StringRes val name: Int,
    @param:StringRes val hint: Int,
    val color: Color,
)

private fun modeOptions(fixed: TvColor) = listOf(
    ModeOption(
        AmbilightMode.FollowVideo,
        R.string.ambilight_follow_video,
        R.string.ambilight_follow_video_hint,
        TelecomandoColors.GlowOrange,
    ),
    ModeOption(
        AmbilightMode.FollowAudio,
        R.string.ambilight_follow_audio,
        R.string.ambilight_follow_audio_hint,
        TelecomandoColors.GlowMagenta,
    ),
    ModeOption(
        AmbilightMode.FixedColor(fixed),
        R.string.ambilight_fixed_color,
        R.string.ambilight_fixed_color_hint,
        fixed.toColor(),
    ),
    ModeOption(
        AmbilightMode.Lounge,
        R.string.ambilight_lounge,
        R.string.ambilight_lounge_hint,
        TelecomandoColors.GlowAmber,
    ),
    ModeOption(
        AmbilightMode.Off,
        R.string.ambilight_off,
        R.string.ambilight_off_hint,
        TelecomandoColors.Disabled,
    ),
)

@Composable
private fun ModeTile(option: ModeOption, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    SelectableTile(
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        accent = if (option.mode == AmbilightMode.Off) TelecomandoColors.Text else option.color,
        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
    ) {
        Row(
            modifier = Modifier.padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(14.dp).background(option.color, CircleShape))
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = stringResource(option.name),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                    text = stringResource(option.hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = TelecomandoColors.TextMuted,
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
private fun Swatches(selected: TvColor?, enabled: Boolean, onPick: (TvColor) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(stringResource(R.string.ambilight_fixed_color))
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            Swatch.entries.forEach { swatch ->
                val label = stringResource(swatch.label)
                val picked = swatch.tvColor == selected
                // The touch target is the whole cell, so it stays at least 48 dp on narrow phones.
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .selectable(
                            selected = picked,
                            enabled = enabled,
                            role = Role.RadioButton,
                            onClick = { onPick(swatch.tvColor) },
                        )
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .border(3.dp, if (picked) TelecomandoColors.Text else Color.Transparent, CircleShape)
                            .padding(5.dp)
                            .background(swatch.tvColor.toColor(), CircleShape),
                    )
                }
            }
        }
    }
}

@Composable
private fun Brightness(value: Int?, enabled: Boolean, onStep: (Int) -> Unit) {
    val range = AmbilightRepository.BRIGHTNESS
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(
            text = value?.let { stringResource(R.string.ambilight_brightness_value, it) }
                ?: stringResource(R.string.ambilight_brightness),
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
        )
        StepKey(
            icon = TelecomandoIcons.Minus,
            label = stringResource(R.string.ambilight_brightness_down),
            enabled = enabled && value != null && value > range.first,
            onClick = { onStep(-1) },
        )
        StepKey(
            icon = TelecomandoIcons.Plus,
            label = stringResource(R.string.ambilight_brightness_up),
            enabled = enabled && value != null && value < range.last,
            onClick = { onStep(1) },
        )
    }
}

@Composable
private fun StepKey(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    RemoteKey(onClick = onClick, enabled = enabled, modifier = Modifier.size(48.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            modifier = Modifier.size(18.dp),
            tint = if (enabled) TelecomandoColors.Text else TelecomandoColors.Standby,
        )
    }
}
