package com.lucaquaglio.telecomando.feature.widget

import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.remote.KeySender
import com.lucaquaglio.telecomando.core.data.remote.TvPower
import com.lucaquaglio.telecomando.core.model.PairedTv
import com.lucaquaglio.telecomando.core.network.TvError
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.audio.TvVolume
import com.lucaquaglio.telecomando.core.network.input.TvKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickRemoteTest {
    private val tv = PairedTv("192.168.1.20", "Philips 65OLED803", "dev", "key", "ab".repeat(32))
    private val on = ConnectionState.Connected(tv)
    private val standby = ConnectionState.Standby(tv)
    private val connection = MutableStateFlow<ConnectionState>(on)
    private val pressed = mutableListOf<TvKey>()
    private var result: TvResult<Unit> = TvResult.Success(Unit)
    private var ambilight: Boolean? = true
    private var volume: TvVolume? = TvVolume(12)

    /** Volumes the TV still reports after a key, before the new one. */
    private val late = ArrayDeque<TvVolume>()

    /** What the TV does with a key. */
    private var onKey: () -> Unit = {}

    private fun TestScope.remote() = QuickRemote(
        power = TvPower(connection, backgroundScope),
        keysOf = {
            KeySender { key ->
                pressed += key
                onKey()
                result
            }
        },
        volume = { late.removeFirstOrNull() ?: volume },
        ambilight = { ambilight },
    )

    @Test
    fun `volume shows what the TV says it became`() = runTest {
        val remote = remote()
        onKey = { volume = TvVolume(13) }
        assertEquals(QuickResult.Volume(13), remote.run(QuickCommand.VolumeUp, tv, on))
        onKey = {
            late += TvVolume(13)
            volume = TvVolume(12)
        }
        assertEquals(QuickResult.Volume(12), remote.run(QuickCommand.VolumeDown, tv, on))
        // At the end of the scale it stays the same.
        onKey = {}
        assertEquals(QuickResult.Volume(12), remote.run(QuickCommand.VolumeDown, tv, on))
        volume = null
        assertEquals(QuickResult.Sent, remote.run(QuickCommand.VolumeDown, tv, on))
        assertEquals(listOf(TvKey.VolumeUp) + List(3) { TvKey.VolumeDown }, pressed)
    }

    @Test
    fun `power says how the TV ended up`() = runTest {
        val remote = remote()
        onKey = { connection.value = standby }
        assertEquals(QuickResult.TvOff, remote.run(QuickCommand.Power, tv, on))
        onKey = { connection.value = on }
        assertEquals(QuickResult.TvOn, remote.run(QuickCommand.Power, tv, standby))
        onKey = {}
        assertEquals(QuickResult.Failed, remote.run(QuickCommand.Power, tv, on))
    }

    @Test
    fun `nothing but power is sent to a TV that is off`() = runTest {
        assertEquals(QuickResult.TvOff, remote().run(QuickCommand.VolumeUp, tv, standby))
        assertEquals(QuickResult.TvOff, remote().run(QuickCommand.Ambilight, tv, standby))
        assertEquals(emptyList<TvKey>(), pressed)
    }

    @Test
    fun `a TV that doesn't answer gets nothing`() = runTest {
        val remote = remote()
        QuickCommand.entries.forEach { assertEquals(QuickResult.NotConnected, remote.run(it, tv, null)) }
        assertEquals(emptyList<TvKey>(), pressed)
    }

    @Test
    fun `Ambilight and refused keys are reported`() = runTest {
        val remote = remote()
        assertEquals(QuickResult.AmbilightOn, remote.run(QuickCommand.Ambilight, tv, on))
        ambilight = false
        assertEquals(QuickResult.AmbilightOff, remote.run(QuickCommand.Ambilight, tv, on))
        ambilight = null
        assertEquals(QuickResult.Failed, remote.run(QuickCommand.Ambilight, tv, on))
        result = TvResult.Failure(TvError.Http(500))
        assertEquals(QuickResult.Failed, remote.run(QuickCommand.VolumeUp, tv, on))
    }
}
