package com.lucaquaglio.telecomando.feature.pairing

import com.lucaquaglio.telecomando.core.data.pairing.PairingRepository
import com.lucaquaglio.telecomando.core.model.PairedTv
import com.lucaquaglio.telecomando.core.network.TvError
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.feature.pairing.navigation.PinRoute
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PinViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val pairing = FakePairing()
    private val route = PinRoute("192.168.1.20", "Philips 65OLED803")

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `the TV is asked for a code as soon as the screen opens`() = runTest(dispatcher) {
        val vm = PinViewModel(route, pairing)
        assertEquals(PinStep.Requesting, vm.uiState.value.step)
        advanceUntilIdle()
        assertEquals(PinStep.Entering, vm.uiState.value.step)
        assertEquals(listOf("192.168.1.20"), pairing.starts)
    }

    @Test
    fun `only four digits are kept and then pairing is possible`() = runTest(dispatcher) {
        val vm = PinViewModel(route, pairing)
        advanceUntilIdle()
        vm.onPinChange("12a345")
        assertEquals("1234", vm.uiState.value.pin)
        assertEquals(true, vm.uiState.value.canPair)
    }

    @Test
    fun `the right code pairs`() = runTest(dispatcher) {
        val vm = PinViewModel(route, pairing)
        advanceUntilIdle()
        vm.onPinChange("1234")
        vm.pair()
        advanceUntilIdle()
        assertEquals(PinStep.Paired, vm.uiState.value.step)
        assertEquals(listOf("1234"), pairing.pins)
    }

    @Test
    fun `a wrong code shows an error and asks the TV for a new one`() = runTest(dispatcher) {
        pairing.confirmResult = TvResult.Failure(TvError.WrongPin)
        val vm = PinViewModel(route, pairing)
        advanceUntilIdle()
        vm.onPinChange("0000")
        vm.pair()
        advanceUntilIdle()
        val state = vm.uiState.value
        assertEquals(PinStep.Entering, state.step)
        assertEquals(PinError.WrongPin, state.error)
        assertEquals("", state.pin)
        assertEquals(2, pairing.starts.size)
    }

    @Test
    fun `an unreachable TV offers a retry`() = runTest(dispatcher) {
        pairing.startResult = TvResult.Failure(TvError.Offline)
        val vm = PinViewModel(route, pairing)
        advanceUntilIdle()
        assertEquals(PinStep.Failed, vm.uiState.value.step)
        assertEquals(PinError.Unreachable, vm.uiState.value.error)
        assertFalse(vm.uiState.value.canPair)

        pairing.startResult = TvResult.Success(2L)
        vm.requestCode()
        advanceUntilIdle()
        assertEquals(PinStep.Entering, vm.uiState.value.step)
        assertNull(vm.uiState.value.error)
    }

    @Test
    fun `full-width digits are sent as ASCII`() = runTest(dispatcher) {
        val vm = PinViewModel(route, pairing)
        advanceUntilIdle()
        vm.onPinChange("１２３４")
        assertEquals("1234", vm.uiState.value.pin)
    }

    @Test
    fun `a failed save keeps the code so Pair retries`() = runTest(dispatcher) {
        pairing.confirmResult = TvResult.Failure(TvError.Storage)
        val vm = PinViewModel(route, pairing)
        advanceUntilIdle()
        vm.onPinChange("1234")
        vm.pair()
        advanceUntilIdle()
        assertEquals(PinError.Storage, vm.uiState.value.error)
        assertEquals(true, vm.uiState.value.canPair)
        assertEquals(1, pairing.starts.size)
    }

    @Test
    fun `restored after pairing finished goes straight to paired`() = runTest(dispatcher) {
        pairing.pairedSince = true
        val vm = PinViewModel(route, pairing)
        advanceUntilIdle()
        assertEquals(PinStep.Paired, vm.uiState.value.step)
        assertEquals(emptyList<String>(), pairing.starts)
    }

    private class FakePairing : PairingRepository {
        var startResult: TvResult<Long> = TvResult.Success(1L)
        var pairedSince = false
        var confirmResult: TvResult<PairedTv> =
            TvResult.Success(PairedTv("192.168.1.20", "Philips 65OLED803", "dev", "key", "ab".repeat(32)))
        val starts = mutableListOf<String>()
        val pins = mutableListOf<String>()

        override suspend fun start(host: String, name: String): TvResult<Long> {
            starts += host
            return startResult
        }

        override suspend fun confirm(pin: String): TvResult<PairedTv> {
            pins += pin
            return confirmResult
        }

        override suspend fun isPairedSince(host: String, sinceMillis: Long) = pairedSince

        override fun cancel(id: Long) = Unit
    }
}
