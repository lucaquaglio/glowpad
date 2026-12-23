package com.lucaquaglio.glowpad.feature.remote

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lucaquaglio.glowpad.core.data.connection.ConnectionState
import com.lucaquaglio.glowpad.core.designsystem.component.RemoteKey
import com.lucaquaglio.glowpad.core.designsystem.icon.GlowpadIcons
import com.lucaquaglio.glowpad.core.designsystem.theme.GlowpadColors

/**
 * Turns the TV off, or on again from standby, or wakes it with Wake-on-LAN while it doesn't answer. Light while the
 * TV is on, like the mock; greyed out while the phone may not use the network or the TV is still [switching],
 * because the TV's power key is a toggle and a second tap would undo the first.
 */
@Composable
internal fun PowerButton(
    connection: ConnectionState,
    switching: Boolean,
    reachable: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val on = connection is ConnectionState.Connected
    val off = connection is ConnectionState.Standby || connection is ConnectionState.Offline
    val enabled = reachable && !switching && (on || off)
    // While the TV is off, "Turn the TV on" is the big button below: two with the same name confuse TalkBack.
    val label = if (on) R.string.remote_power_off else R.string.remote_key_standby
    RemoteKey(
        onClick = onClick,
        modifier = modifier.size(48.dp),
        enabled = enabled,
        shape = CircleShape,
        containerColor = if (on && enabled) GlowpadColors.Text else GlowpadColors.Surface,
    ) {
        Icon(
            imageVector = GlowpadIcons.Power,
            contentDescription = stringResource(label),
            modifier = Modifier.size(22.dp),
            tint = when {
                !enabled -> GlowpadColors.Standby
                on -> GlowpadColors.Ink
                else -> GlowpadColors.Text
            },
        )
    }
}
