package com.lucaquaglio.telecomando.core.data

import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.remote.TvPower
import com.lucaquaglio.telecomando.core.model.PairedTv
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.input.TvKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class TvPowerTest {
    private val tv = PairedTv("192.168.1.20", "Philips 65OLED803", "dev", "key", "ab".repeat(32))
    private val connection = MutableStateFlow<ConnectionState>(ConnectionState.NoTv)
    private val power = TvPower(connection)
    private val pressed = mutableListOf<TvKey>()
    private val press: suspend (TvKey) -> TvResult<Unit> = {
        pressed += it
        TvResult.Success(Unit)
    }

    @Test
    fun `a tap from outside the app waits until the TV has said how it is`() = runTest {
        launch { power.toggleOnceKnown(press) }
        advanceTimeBy(500)
        connection.value = ConnectionState.Connecting(tv)
        advanceTimeBy(500)
        assertEquals(emptyList<TvKey>(), pressed)
        connection.value = ConnectionState.Connected(tv)
        runCurrent()
        assertEquals(listOf(TvKey.Standby), pressed)
        assertEquals(true, power.switching.value)
        connection.value = ConnectionState.Standby(tv)
        runCurrent()
        assertEquals(false, power.switching.value)
    }

    @Test
    fun `a tap from outside the app is dropped if the TV doesn't answer`() = runTest {
        launch { power.toggleOnceKnown(press) }
        advanceTimeBy(5_100)
        // Back much later: the TV must not switch by itself.
        connection.value = ConnectionState.Connected(tv)
        advanceUntilIdle()
        assertEquals(emptyList<TvKey>(), pressed)
    }

    @Test
    fun `taps from the app and from outside count as one while the TV switches`() = runTest {
        connection.value = ConnectionState.Connected(tv)
        launch { power.toggle(press) }
        runCurrent()
        launch { power.toggleOnceKnown(press) }
        runCurrent()
        assertEquals(listOf(TvKey.Standby), pressed)
    }
}
