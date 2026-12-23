package com.lucaquaglio.glowpad.core.data

import com.lucaquaglio.glowpad.core.data.connection.ConnectionState
import com.lucaquaglio.glowpad.core.data.remote.TvPower
import com.lucaquaglio.glowpad.core.data.remote.WakeFailure
import com.lucaquaglio.glowpad.core.model.PairedTv
import com.lucaquaglio.glowpad.core.network.TvResult
import com.lucaquaglio.glowpad.core.network.input.TvKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TvPowerTest {
    private val tv = PairedTv("192.168.1.20", "Philips 65OLED803", "dev", "key", "ab".repeat(32))
    private val connection = MutableStateFlow<ConnectionState>(ConnectionState.NoTv)
    private val pressed = mutableListOf<TvKey>()
    private val press: suspend (TvKey) -> TvResult<Unit> = {
        pressed += it
        TvResult.Success(Unit)
    }

    private var wakes = 0
    private var retries = 0

    private fun TestScope.power() = TvPower(
        connection = connection,
        scope = backgroundScope,
        waker = {
            wakes++
            true
        },
        retry = { retries++ },
    )

    private val wakeable = tv.copy(macAddresses = listOf("aa:bb:cc:00:11:22"))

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
        assertEquals(false, power.turningOn.value)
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
    fun `an offline TV is woken until it answers`() = runTest {
        val power = power()
        connection.value = ConnectionState.Offline(wakeable)
        launch { power.toggle(press = press) }
        runCurrent()
        assertEquals(true, power.switching.value)
        assertEquals(true, power.turningOn.value)
        advanceTimeBy(4_100)
        assertEquals(3, wakes)
        assertEquals(3, retries)
        connection.value = ConnectionState.Connected(wakeable)
        runCurrent()
        advanceTimeBy(10_000)
        assertEquals(3, wakes)
        assertEquals(false, power.switching.value)
        assertEquals(false, power.turningOn.value)
        assertEquals(emptyList<TvKey>(), pressed)
        assertNull(power.wakeFailure.value)
    }

    @Test
    fun `a TV that only wakes to standby gets the power key as well`() = runTest {
        val power = power()
        connection.value = ConnectionState.Offline(wakeable)
        launch { power.toggle(press = press) }
        runCurrent()
        connection.value = ConnectionState.Standby(wakeable)
        runCurrent()
        assertEquals(listOf(TvKey.Standby), pressed)
        assertEquals(true, power.switching.value)
        assertEquals(true, power.turningOn.value)
        connection.value = ConnectionState.Connected(wakeable)
        runCurrent()
        assertEquals(false, power.switching.value)
        assertEquals(false, power.turningOn.value)
    }

    @Test
    fun `a TV that went on by itself doesn't get the power key`() = runTest {
        val power = power()
        connection.value = ConnectionState.Offline(wakeable)
        launch { power.toggle(press = press) }
        runCurrent()
        // Seen in standby, but on by the time the wake has stopped.
        connection.value = ConnectionState.Standby(wakeable)
        connection.value = ConnectionState.Connected(wakeable)
        runCurrent()
        assertEquals(emptyList<TvKey>(), pressed)
    }

    @Test
    fun `choosing another TV stops the wake`() = runTest {
        val power = power()
        connection.value = ConnectionState.Offline(wakeable)
        launch { power.toggle(press = press) }
        runCurrent()
        val other = tv.copy(deviceId = "other")
        connection.value = ConnectionState.Standby(other)
        runCurrent()
        assertEquals(false, power.switching.value)
        assertNull(power.wakeFailure.value)
        assertEquals(emptyList<TvKey>(), pressed)
        advanceTimeBy(10_000)
        assertEquals(1, wakes)
    }

    @Test
    fun `a TV that never answers is reported`() = runTest {
        val power = power()
        connection.value = ConnectionState.Offline(wakeable)
        launch { power.toggle(press = press) }
        advanceTimeBy(30_100)
        assertEquals(false, power.switching.value)
        assertEquals(WakeFailure(wakeable.id, WakeFailure.Reason.NoAnswer), power.wakeFailure.value)
        // The next tap tries again.
        launch { power.toggle(press = press) }
        runCurrent()
        assertNull(power.wakeFailure.value)
    }

    @Test
    fun `a TV without a known address can't be woken`() = runTest {
        val power = power()
        connection.value = ConnectionState.Offline(tv)
        power.toggle(press = press)
        assertEquals(0, wakes)
        assertEquals(false, power.switching.value)
        assertEquals(WakeFailure(tv.id, WakeFailure.Reason.UnknownAddress), power.wakeFailure.value)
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
