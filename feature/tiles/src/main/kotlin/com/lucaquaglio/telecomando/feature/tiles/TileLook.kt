package com.lucaquaglio.telecomando.feature.tiles

import android.service.quicksettings.Tile
import androidx.annotation.StringRes
import com.lucaquaglio.telecomando.core.data.connection.BackgroundAccess
import com.lucaquaglio.telecomando.core.data.connection.ConnectionState

/** One of [Tile]'s states and the line under the tile's name. Android ignores taps on unavailable tiles. */
internal data class TileLook(val state: Int, @StringRes val subtitle: Int)

/**
 * [granted] is [BackgroundAccess.granted]: without it the TV may be fine, so the tile stays tappable, and the tap
 * brings the access.
 */
internal fun powerLook(connection: ConnectionState, switching: Boolean, granted: Boolean): TileLook = when {
    switching -> TileLook(Tile.STATE_UNAVAILABLE, R.string.tile_switching)
    connection is ConnectionState.Connected -> TileLook(Tile.STATE_ACTIVE, R.string.tile_on)
    connection is ConnectionState.Standby -> TileLook(Tile.STATE_INACTIVE, R.string.tile_off)
    !granted && connection.mayAnswer() -> TileLook(Tile.STATE_INACTIVE, R.string.tile_tap_power)
    else -> unreachable(connection)
}

/** [muted] is null until the TV has said. */
internal fun muteLook(connection: ConnectionState, muted: Boolean?, granted: Boolean): TileLook = when {
    connection is ConnectionState.Standby -> TileLook(Tile.STATE_UNAVAILABLE, R.string.tile_tv_off)
    !granted && connection.mayAnswer() -> TileLook(Tile.STATE_INACTIVE, R.string.tile_tap_mute)
    connection !is ConnectionState.Connected -> unreachable(connection)
    muted == null -> TileLook(Tile.STATE_UNAVAILABLE, R.string.tile_connecting)
    muted -> TileLook(Tile.STATE_ACTIVE, R.string.tile_muted)
    else -> TileLook(Tile.STATE_INACTIVE, R.string.tile_sound_on)
}

private fun ConnectionState.mayAnswer() = this is ConnectionState.Connecting || this is ConnectionState.Offline

private fun unreachable(connection: ConnectionState) = TileLook(
    Tile.STATE_UNAVAILABLE,
    if (connection is ConnectionState.Connecting) R.string.tile_connecting else R.string.tile_not_connected,
)
