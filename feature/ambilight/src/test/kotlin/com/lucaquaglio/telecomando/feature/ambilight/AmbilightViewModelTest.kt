package com.lucaquaglio.telecomando.feature.ambilight

import com.lucaquaglio.telecomando.core.data.ambilight.AmbilightMode
import com.lucaquaglio.telecomando.core.data.ambilight.AmbilightRepository
import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.model.PairedTv
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class AmbilightViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val paired = PairedTv("192.168.1.20", "Philips 65OLED803", "dev", "key", "ab".repeat(32))
    private val connection = MutableStateFlow<ConnectionState>(ConnectionState.Connected(paired))

    /** Reads take 50 ms and hold the value from when they started; writes take 200 ms. */
    private class FakeAmbilight : AmbilightRepository {
        var mode: AmbilightMode? = AmbilightMode.FollowVideo
        var brightness: Int? = 5
        var accepts = true
        var brightnessReadMillis = 50L
        val brightnesses = mutableListOf<Int>()

        override suspend fun mode() = mode.also { delay(50) }

        override suspend fun setMode(mode: AmbilightMode): Boolean {
            delay(200)
            if (accepts) this.mode = mode
            return accepts
        }

        override suspend fun brightness() = brightness.also { delay(brightnessReadMillis) }

        override suspend fun setBrightness(value: Int): Boolean {
            delay(200)
            brightnesses += value
            if (accepts) brightness = value
            return accepts
        }
    }

    private val tv = FakeAmbilight()
    private val viewModel by lazy { AmbilightViewModel(connection, tv) }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.open() {
        backgroundScope.launch { viewModel.state.collect {} }
        advanceTimeBy(100)
    }

    @Test
    fun `changes made with the TV's own remote show up`() = runTest(dispatcher) {
        open()
        assertEquals(AmbilightState(AmbilightMode.FollowVideo, brightness = 5), viewModel.state.value)
        tv.mode = AmbilightMode.Off
        advanceTimeBy(2_100)
        assertEquals(AmbilightMode.Off, viewModel.state.value.mode)
    }

    @Test
    fun `a tapped mode shows at once and an older read doesn't undo it`() = runTest(dispatcher) {
        open()
        // The next read starts at 2050 ms and answers at 2100 ms; the tap falls in between.
        advanceTimeBy(1_970)
        viewModel.setMode(AmbilightMode.Lounge)
        advanceTimeBy(5)
        val seen = mutableSetOf<AmbilightMode?>()
        backgroundScope.launch { viewModel.state.collect { seen += it.mode } }
        advanceTimeBy(4_000)
        assertEquals(setOf<AmbilightMode?>(AmbilightMode.Lounge), seen)
    }

    @Test
    fun `a refused mode goes back to the TV's and says so until a change works`() = runTest(dispatcher) {
        open()
        tv.accepts = false
        viewModel.setMode(AmbilightMode.Off)
        advanceTimeBy(300)
        assertEquals(AmbilightState(AmbilightMode.FollowVideo, 5, failed = true), viewModel.state.value)
        tv.accepts = true
        viewModel.setMode(AmbilightMode.Off)
        advanceTimeBy(300)
        assertEquals(AmbilightState(AmbilightMode.Off, 5), viewModel.state.value)
    }

    @Test
    fun `an older refusal doesn't hide that a newer change worked`() = runTest(dispatcher) {
        open()
        tv.accepts = false
        tv.brightnessReadMillis = 1_000
        viewModel.stepBrightness(1)
        advanceTimeBy(210)
        tv.accepts = true
        viewModel.setMode(AmbilightMode.Off)
        advanceTimeBy(1_500)
        assertEquals(AmbilightState(AmbilightMode.Off, 5), viewModel.state.value)
    }

    @Test
    fun `quick brightness taps add up and stop at the end of the range`() = runTest(dispatcher) {
        open()
        repeat(9) { viewModel.stepBrightness(1) }
        advanceTimeBy(500)
        assertEquals(10, viewModel.state.value.brightness)
        assertEquals((6..10).toList(), tv.brightnesses)
    }

    @Test
    fun `an unknown brightness can't be stepped`() = runTest(dispatcher) {
        tv.brightness = null
        open()
        viewModel.stepBrightness(1)
        advanceTimeBy(500)
        assertEquals(AmbilightState(AmbilightMode.FollowVideo), viewModel.state.value)
        assertEquals(emptyList<Int>(), tv.brightnesses)
    }

    @Test
    fun `nothing is shown while the TV isn't connected`() = runTest(dispatcher) {
        open()
        connection.value = ConnectionState.Standby(paired)
        advanceTimeBy(10)
        assertEquals(AmbilightState(), viewModel.state.value)
    }
}
