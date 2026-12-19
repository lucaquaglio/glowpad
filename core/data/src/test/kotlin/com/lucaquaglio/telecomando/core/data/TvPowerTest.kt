package com.lucaquaglio.telecomando.core.data

import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.remote.TvPower
import com.lucaquaglio.telecomando.core.model.PairedTv
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.input.TvKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class TvPowerTest {
    private val tv = PairedTv("192.168.1.20", "Philips 65OLED803", "dev", "key", "ab".repeat(32))
    private val connection = MutableStateFlow<ConnectionState>(ConnectionState.NoTv)
    private val pressed = mutableListOf<TvKey>()
    private val press: suspend (TvKey) -> TvResult<Unit> = {
        pressed += it
        TvResult.Success(Unit)
    }

    private fun TestScope.power() = TvPower(connection, backgroundScope)

    @Test
    fun `taps count as one while the TV switches`() = runTest {
        val power = power()
        connection.value = ConnectionState.Connected(tv)
        repeat(2) {
            launch { power.toggle(press = press) }
            runCurrent()
        }
        assertEquals(listOf(TvKey.Standby), pressed)
        assertEquals(true, power.switching.value)
        connection.value = ConnectionState.Standby(tv)
        runCurrent()
        assertEquals(false, power.switching.value)
    }

    @Test
    fun `another TV's state doesn't mean that this one has switched`() = runTest {
        val power = power()
        connection.value = ConnectionState.Connected(tv)
        launch { power.toggle(press = press) }
        runCurrent()
        connection.value = ConnectionState.Standby(tv.copy(deviceId = "other"))
        runCurrent()
        assertEquals(true, power.switching.value)
        connection.value = ConnectionState.Standby(tv)
        runCurrent()
        assertEquals(false, power.switching.value)
    }

    @Test
    fun `leaving the screen doesn't let a second tap undo the first`() = runTest {
        val power = power()
        connection.value = ConnectionState.Connected(tv)
        val screen = launch { power.toggle(press = press) }
        runCurrent()
        screen.cancel()
        runCurrent()
        launch { power.toggle(press = press) }
        runCurrent()
        assertEquals(listOf(TvKey.Standby), pressed)
        // The TV never says: taps work again after ten seconds.
        advanceTimeBy(10_100)
        assertEquals(false, power.switching.value)
    }
}
