package com.lucaquaglio.glowpad.feature.remote

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.lucaquaglio.glowpad.core.data.remote.WakeFailure
import com.lucaquaglio.glowpad.core.designsystem.component.PrimaryButton
import com.lucaquaglio.glowpad.core.designsystem.theme.GlowpadColors
import com.lucaquaglio.glowpad.core.model.PairedTv

/** The button that turns the TV on. Not [enabled] while the TV is still switching, on or off: [running] tells which. */
internal class TurnOn(val running: Boolean, val enabled: Boolean, val onClick: () -> Unit)

/** The TV is off: turning it on is the way forward, and it takes a while. */
@Composable
internal fun TurnOnPrompt(body: String, turnOn: TurnOn) {
    Text(
        text = if (turnOn.running) stringResource(R.string.remote_turning_on_body) else body,
        style = MaterialTheme.typography.bodyMedium,
        color = GlowpadColors.TextMuted,
    )
    PrimaryButton(
        text = stringResource(if (turnOn.running) R.string.remote_status_turning_on else R.string.remote_power_on),
        onClick = turnOn.onClick,
        enabled = turnOn.enabled,
    )
}

/**
 * A paired TV that doesn't answer is most likely in deep standby, so it's treated as off. It could also have left the
 * network, which looks the same from here: finding it again stays available below.
 */
@Composable
internal fun OfflinePrompt(tv: PairedTv, wakeFailure: WakeFailure.Reason?, turnOn: TurnOn, onFind: () -> Unit) {
    if (tv.macAddresses.isEmpty()) {
        // It can't be woken from here yet, so there is no button that would only fail.
        Text(
            text = stringResource(R.string.remote_wake_unknown_address),
            style = MaterialTheme.typography.bodyMedium,
            color = GlowpadColors.TextMuted,
        )
    } else {
        val body = if (wakeFailure == null) R.string.remote_offline_body else R.string.remote_wake_no_answer
        TurnOnPrompt(stringResource(body), turnOn)
    }
    TextButton(onClick = onFind, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.remote_find_again),
            style = MaterialTheme.typography.labelLarge,
            color = GlowpadColors.Text,
        )
    }
}
