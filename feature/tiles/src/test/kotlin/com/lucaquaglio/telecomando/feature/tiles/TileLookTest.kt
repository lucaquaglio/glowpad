package com.lucaquaglio.telecomando.feature.tiles

import android.service.quicksettings.Tile
import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.model.PairedTv
import org.junit.Assert.assertEquals
import org.junit.Test

class TileLookTest {
    private val tv = PairedTv("192.168.1.20", "Philips 65OLED803", "dev", "key", "ab".repeat(32))
    private val on = ConnectionState.Connected(tv)
    private val standby = ConnectionState.Standby(tv)
    private val unreachable = listOf(
        ConnectionState.NoTv,
        ConnectionState.Offline(tv),
        ConnectionState.Unauthorized(tv),
        ConnectionState.CertificateChanged(tv),
    )

    @Test
    fun `power follows the TV and can't be tapped while it switches`() {
        assertEquals(TileLook(Tile.STATE_ACTIVE, R.string.tile_on), powerLook(on, switching = false, granted = true))
        assertEquals(
            TileLook(Tile.STATE_INACTIVE, R.string.tile_off),
            powerLook(standby, switching = false, granted = true),
        )
        assertEquals(
            TileLook(Tile.STATE_UNAVAILABLE, R.string.tile_switching),
            powerLook(on, switching = true, granted = true),
        )
    }

    @Test
    fun `mute can be tapped only once the TV has said whether it's muted`() {
        assertEquals(TileLook(Tile.STATE_ACTIVE, R.string.tile_muted), muteLook(on, muted = true, granted = true))
        assertEquals(TileLook(Tile.STATE_INACTIVE, R.string.tile_sound_on), muteLook(on, muted = false, granted = true))
        assertEquals(
            TileLook(Tile.STATE_UNAVAILABLE, R.string.tile_connecting),
            muteLook(on, muted = null, granted = true),
        )
        assertEquals(
            TileLook(Tile.STATE_UNAVAILABLE, R.string.tile_tv_off),
            muteLook(standby, muted = null, granted = true),
        )
    }

    @Test
    fun `a TV the app may just be unable to reach can be tapped`() {
        listOf(ConnectionState.Connecting(tv), ConnectionState.Offline(tv)).forEach {
            assertEquals(
                TileLook(Tile.STATE_INACTIVE, R.string.tile_tap_power),
                powerLook(it, switching = false, granted = false),
            )
            assertEquals(
                TileLook(Tile.STATE_INACTIVE, R.string.tile_tap_mute),
                muteLook(it, muted = null, granted = false),
            )
        }
        val offline = TileLook(Tile.STATE_UNAVAILABLE, R.string.tile_not_connected)
        assertEquals(offline, powerLook(ConnectionState.NoTv, switching = false, granted = false))
        assertEquals(offline, muteLook(ConnectionState.Unauthorized(tv), muted = null, granted = false))
    }

    @Test
    fun `without a TV that answers both are unavailable`() {
        val offline = TileLook(Tile.STATE_UNAVAILABLE, R.string.tile_not_connected)
        unreachable.forEach {
            assertEquals(offline, powerLook(it, switching = false, granted = true))
            assertEquals(offline, muteLook(it, muted = null, granted = true))
        }
        val connecting = TileLook(Tile.STATE_UNAVAILABLE, R.string.tile_connecting)
        assertEquals(connecting, powerLook(ConnectionState.Connecting(tv), switching = false, granted = true))
        assertEquals(connecting, muteLook(ConnectionState.Connecting(tv), muted = null, granted = true))
    }
}
