package com.lucaquaglio.telecomando.feature.remote

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.designsystem.component.RemoteKey
import com.lucaquaglio.telecomando.core.designsystem.icon.TelecomandoIcons
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoColors

/**
 * Turns the TV off, or on again from standby. Light while the TV is on, like the mock; greyed out while the TV
 * can't be reached or is still [switching], because the TV's power key is a toggle and a second tap would undo
 * the first.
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
    val enabled = reachable && !switching && (on || connection is ConnectionState.Standby)
    val label = when {
        on -> R.string.remote_power_off
        connection is ConnectionState.Standby -> R.string.remote_power_on
        else -> R.string.remote_key_standby
    }
    RemoteKey(
        onClick = onClick,
        modifier = modifier.size(48.dp),
        enabled = enabled,
        shape = CircleShape,
        containerColor = if (on && enabled) TelecomandoColors.Text else TelecomandoColors.Surface,
    ) {
        Icon(
            imageVector = TelecomandoIcons.Power,
            contentDescription = stringResource(label),
            modifier = Modifier.size(22.dp),
            tint = when {
                !enabled -> TelecomandoColors.Standby
                on -> TelecomandoColors.Ink
                else -> TelecomandoColors.Text
            },
        )
    }
}
