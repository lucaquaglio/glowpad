package com.lucaquaglio.telecomando.core.data

import app.cash.turbine.test
import com.lucaquaglio.telecomando.core.data.discovery.NetworkTvDiscovery
import com.lucaquaglio.telecomando.core.data.discovery.TvProbe
import com.lucaquaglio.telecomando.core.data.discovery.neighbours
import com.lucaquaglio.telecomando.core.model.DiscoveredTv
import com.lucaquaglio.telecomando.core.model.DiscoverySource
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.net.Inet4Address
import java.net.InetAddress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class TvDiscoveryTest {
    private val probe = mockk<TvProbe>()

    private fun discovery(
        announced: Flow<Pair<String, DiscoverySource>> = emptyFlow(),
        scanned: Flow<String> = emptyFlow(),
    ) = NetworkTvDiscovery({ announced }, { scanned }, probe)

    @Test
    fun `finds a TV on a network that loses announcements`() = runTest {
        val tv = DiscoveredTv(HOST, "Philips 65OLED803", DiscoverySource.Scan)
        coEvery { probe.probe(HOST, DiscoverySource.Scan) } returns tv
        coEvery { probe.probe("192.168.1.9", any()) } returns null
        discovery(scanned = flowOf("192.168.1.9", HOST)).discover().test {
            assertEquals(emptyList<DiscoveredTv>(), awaitItem())
            assertEquals(listOf(tv), awaitItem())
            expectNoEvents()
            cancel()
        }
    }

    @Test
    fun `asks again when the first answer doesn't come`() = runTest {
        val tv = DiscoveredTv(HOST, "Philips 65OLED803", DiscoverySource.Mdns)
        coEvery { probe.probe(HOST, DiscoverySource.Mdns) } returnsMany listOf(null, tv)
        discovery(announced = flowOf(HOST to DiscoverySource.Mdns)).discover().test {
            awaitItem()
            assertEquals(listOf(tv), awaitItem())
            cancel()
        }
    }

    @Test
    fun `a TV that is both announced and scanned is listed once`() = runTest {
        val tv = DiscoveredTv(HOST, "Philips 65OLED803", DiscoverySource.Ssdp)
        coEvery { probe.probe(HOST, any()) } returns tv
        discovery(flowOf(HOST to DiscoverySource.Ssdp), flowOf(HOST)).discover().test {
            awaitItem()
            assertEquals(listOf(tv), awaitItem())
            testScheduler.advanceUntilIdle()
            expectNoEvents()
            cancel()
        }
        coVerify(exactly = 1) { probe.probe(HOST, any()) }
    }

    @Test
    fun `scans the addresses around the phone's own`() {
        val home = neighbours(ip("192.168.50.20"), 24)
        assertEquals(253, home.size)
        assertEquals("192.168.50.1", home.first())
        assertEquals("192.168.50.254", home.last())
        assertEquals(false, "192.168.50.20" in home)
        assertEquals(listOf("10.0.0.5"), neighbours(ip("10.0.0.6"), 30))
    }

    @Test
    fun `a large network is scanned only near the phone and a single address not at all`() {
        // Inside a large network .0 and .255 are ordinary addresses.
        val large = neighbours(ip("10.1.200.7"), 8)
        assertEquals(255, large.size)
        assertEquals(listOf("10.1.200.0", "10.1.200.255"), listOf(large.first(), large.last()))
        assertEquals("10.0.0.1", neighbours(ip("10.0.0.7"), 8).first())
        assertEquals(setOf("10.1.200"), large.map { it.substringBeforeLast('.') }.toSet())
        assertEquals(emptyList<String>(), neighbours(ip("10.0.0.6"), 32))
    }

    private fun ip(address: String) = InetAddress.getByName(address) as Inet4Address

    private companion object {
        const val HOST = "192.168.1.20"
    }
}
