package com.lucaquaglio.telecomando.feature.widget

import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.remote.LiveValues
import com.lucaquaglio.telecomando.core.data.remote.TvPower
import com.lucaquaglio.telecomando.core.model.PairedTv
import com.lucaquaglio.telecomando.core.network.TvError
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.audio.TvVolume
import com.lucaquaglio.telecomando.core.network.input.TvKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickRemoteTest {
    private val tv = PairedTv("192.168.1.20", "Philips 65OLED803", "dev", "key", "ab".repeat(32))
    private val connection = MutableStateFlow<ConnectionState>(ConnectionState.Connected(tv))
    private val live = MutableStateFlow(LiveValues(TvVolume(12)))
    private val pressed = mutableListOf<TvKey>()
    private var result: TvResult<Unit> = TvResult.Success(Unit)
    private var ambilight: Boolean? = true

    /** What the TV does with a key. */
    private var onKey: (TvKey) -> Unit = {}
    private var volumeRead = 12
    private val remote = QuickRemote(
        power = TvPower(connection),
        live = live,
        refreshLive = { live.value = live.value.copy(volume = TvVolume(volumeRead)) },
        keys = { key ->
            pressed += key
            onKey(key)
            result
        },
        ambilight = { ambilight },
    )

    @Test
    fun `volume shows what the TV says it became`() = runTest {
        onKey = { volumeRead = 13 }
        assertEquals(QuickResult.Volume(13), remote.run(QuickCommand.VolumeUp))
        onKey = { volumeRead = 12 }
        assertEquals(QuickResult.Volume(12), remote.run(QuickCommand.VolumeDown))
        // At the end of the scale it stays the same.
        onKey = {}
        assertEquals(QuickResult.Volume(12), remote.run(QuickCommand.VolumeDown))
        assertEquals(listOf(TvKey.VolumeUp, TvKey.VolumeDown, TvKey.VolumeDown), pressed)
    }

    @Test
    fun `power says how the TV ended up`() = runTest {
        onKey = { connection.value = ConnectionState.Standby(tv) }
        assertEquals(QuickResult.TvOff, remote.run(QuickCommand.Power))
        onKey = { connection.value = ConnectionState.Connected(tv) }
        assertEquals(QuickResult.TvOn, remote.run(QuickCommand.Power))
        onKey = {}
        assertEquals(QuickResult.Failed, remote.run(QuickCommand.Power))
    }

    @Test
    fun `nothing but power is sent to a TV that is off`() = runTest {
        connection.value = ConnectionState.Standby(tv)
        assertEquals(QuickResult.TvOff, remote.run(QuickCommand.VolumeUp))
        assertEquals(QuickResult.TvOff, remote.run(QuickCommand.Ambilight))
        assertEquals(emptyList<TvKey>(), pressed)
    }

    @Test
    fun `a TV that doesn't answer gets nothing`() = runTest {
        connection.value = ConnectionState.Offline(tv)
        QuickCommand.entries.forEach { assertEquals(QuickResult.NotConnected, remote.run(it)) }
        assertEquals(emptyList<TvKey>(), pressed)
    }

    @Test
    fun `Ambilight and refused keys are reported`() = runTest {
        assertEquals(QuickResult.AmbilightOn, remote.run(QuickCommand.Ambilight))
        ambilight = false
        assertEquals(QuickResult.AmbilightOff, remote.run(QuickCommand.Ambilight))
        ambilight = null
        assertEquals(QuickResult.Failed, remote.run(QuickCommand.Ambilight))
        result = TvResult.Failure(TvError.Http(500))
        assertEquals(QuickResult.Failed, remote.run(QuickCommand.VolumeUp))
    }
}
