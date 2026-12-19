package com.lucaquaglio.telecomando.core.network

import com.lucaquaglio.telecomando.core.network.discovery.Ssdp
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SsdpTest {
    @Test
    fun `search message is a valid M-SEARCH`() {
        val message = Ssdp.searchMessage()
        assertTrue(message.startsWith("M-SEARCH * HTTP/1.1\r\n"))
        assertTrue(message.contains("MAN: \"ssdp:discover\"\r\n"))
        assertTrue(message.endsWith("\r\n\r\n"))
    }

    @Test
    fun `parses a reply`() {
        val reply = Ssdp.parse(
            "HTTP/1.1 200 OK\r\nCACHE-CONTROL: max-age=1800\r\n" +
                "LOCATION: http://192.168.1.20:49153/nmrDescription.xml\r\n" +
                "SERVER: Linux/4.9 UPnP/1.0 Philips TV/1.0\r\n" +
                "ST: upnp:rootdevice\r\nUSN: uuid:abc::upnp:rootdevice\r\n\r\n",
            from = "192.168.1.20",
        )!!
        assertEquals("192.168.1.20", reply.host)
        assertEquals("http://192.168.1.20:49153/nmrDescription.xml", reply.location)
        assertTrue(reply.server!!.contains("Philips"))
    }

    @Test
    fun `ignores NOTIFY and garbage`() {
        assertNull(Ssdp.parse("NOTIFY * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\n\r\n", "1.2.3.4"))
        assertNull(Ssdp.parse("", "1.2.3.4"))
    }
}
