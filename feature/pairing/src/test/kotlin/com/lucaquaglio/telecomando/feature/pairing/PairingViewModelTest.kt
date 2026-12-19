package com.lucaquaglio.telecomando.feature.pairing

import com.lucaquaglio.telecomando.core.data.discovery.TvDiscovery
import com.lucaquaglio.telecomando.core.model.DiscoveredTv
import com.lucaquaglio.telecomando.core.model.DiscoverySource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PairingViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val discovery = FakeDiscovery()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `found TVs appear and the first supported one is selected`() = runTest(dispatcher) {
        val vm = PairingViewModel(discovery)
        vm.search()
        advanceTimeBy(100)
        discovery.results.emit(listOf(OLD_TV, LIVING_ROOM))
        advanceTimeBy(100)

        val state = vm.uiState.value
        assertTrue(state.searching)
        assertEquals(2, state.tvs.size)
        assertEquals(LIVING_ROOM.host, state.selectedHost)
    }

    @Test
    fun `search stops on its own`() = runTest(dispatcher) {
        val vm = PairingViewModel(discovery)
        vm.search()
        advanceTimeBy(PairingViewModel.SEARCH_DURATION.inWholeMilliseconds + 1)
        assertFalse(vm.uiState.value.searching)
    }

    @Test
    fun `manual address is validated`() = runTest(dispatcher) {
        val vm = PairingViewModel(discovery)
        vm.onManualAddressChange("192.168.1")
        vm.addManual()
        assertEquals(ManualError.Invalid, vm.uiState.value.manualError)
    }

    @Test
    fun `manual address that answers is added and selected`() = runTest(dispatcher) {
        discovery.probeResult = LIVING_ROOM.copy(host = "10.0.2.2", source = DiscoverySource.Manual)
        val vm = PairingViewModel(discovery)
        vm.onManualAddressChange(" 10.0.2.2 ")
        vm.addManual()
        advanceUntilIdle()
        val state = vm.uiState.value
        assertEquals("10.0.2.2", state.selectedHost)
        assertEquals("", state.manualAddress)
        assertNull(state.manualError)
    }

    @Test
    fun `manual address with no TV shows an error`() = runTest(dispatcher) {
        val vm = PairingViewModel(discovery)
        vm.onManualAddressChange("192.168.1.99")
        vm.addManual()
        advanceUntilIdle()
        assertEquals(ManualError.NotFound("192.168.1.99"), vm.uiState.value.manualError)
    }

    @Test
    fun `a second submit while probing is ignored`() = runTest(dispatcher) {
        val vm = PairingViewModel(discovery)
        vm.onManualAddressChange("192.168.1.99")
        vm.addManual()
        vm.addManual()
        advanceUntilIdle()
        assertEquals(1, discovery.probes)
    }

    private class FakeDiscovery : TvDiscovery {
        val results = MutableSharedFlow<List<DiscoveredTv>>()
        var probeResult: DiscoveredTv? = null
        var probes = 0

        override fun discover(): Flow<List<DiscoveredTv>> = results

        override suspend fun probe(host: String): DiscoveredTv? {
            probes++
            return probeResult
        }
    }

    private companion object {
        val LIVING_ROOM = DiscoveredTv("192.168.1.20", "Philips 65OLED803", DiscoverySource.Mdns)
        val OLD_TV = DiscoveredTv("192.168.1.30", "Philips 42PFL", DiscoverySource.Ssdp, supported = false)
    }
}
