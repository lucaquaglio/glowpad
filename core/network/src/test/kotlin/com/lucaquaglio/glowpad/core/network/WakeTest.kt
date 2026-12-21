package com.lucaquaglio.glowpad.core.network

import com.lucaquaglio.glowpad.core.network.wake.MagicPacket
import com.lucaquaglio.glowpad.core.network.wake.macAddresses
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class WakeTest {
    @Test
    fun `hardware addresses are normalized`() {
        assertEquals("aa:bb:cc:00:11:22", MagicPacket.normalize(" AA-BB-CC-00-11-22 "))
        assertEquals("aa:bb:cc:00:11:22", MagicPacket.normalize("aabbcc001122"))
        assertNull(MagicPacket.normalize("00:00:00:00:00:00"))
        assertNull(MagicPacket.normalize("not a mac"))
    }

    @Test
    fun `a magic packet is six 0xFF bytes and the address sixteen times`() {
        val packet = MagicPacket.of("aa:bb:cc:00:11:22")
        assertEquals(102, packet.size)
        assertArrayEquals(ByteArray(6) { -1 }, packet.copyOfRange(0, 6))
        val address = byteArrayOf(0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte(), 0x00, 0x11, 0x22)
        for (i in 0 until 16) assertArrayEquals(address, packet.copyOfRange(6 + i * 6, 12 + i * 6))
    }

    @Test
    fun `the wired address comes first`() = runTest {
        val tv = JointSpaceClient(
            endpoint = TvEndpoint("192.168.1.20"),
            engine = MockEngine { request ->
                assertEquals("/6/network/devices", request.url.encodedPath)
                respond(
                    """
                    [{"id":"wlan0","type":"Wifi","mac":"AA:BB:CC:00:11:33","wake-on-lan":"Enabled"},
                     {"id":"eth0","type":"Ethernet","mac":"aa:bb:cc:00:11:22"},
                     {"id":"p2p0","type":"Wifi"}]
                    """.trimIndent(),
                    HttpStatusCode.OK,
                    headersOf(HttpHeaders.ContentType, "application/json"),
                )
            },
            credentials = { null },
        )
        assertEquals(TvResult.Success(listOf("aa:bb:cc:00:11:22", "aa:bb:cc:00:11:33")), tv.macAddresses())
    }
}
