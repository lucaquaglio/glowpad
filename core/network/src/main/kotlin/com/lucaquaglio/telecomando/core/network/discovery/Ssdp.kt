package com.lucaquaglio.telecomando.core.network.discovery

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

/** One reply to an SSDP M-SEARCH. */
data class SsdpResponse(
    val host: String,
    val location: String?,
    val server: String?,
    val searchTarget: String?,
    val usn: String?,
)

/** SSDP (UPnP) discovery: the fallback when mDNS finds nothing, since Philips TVs answer UPnP searches. */
object Ssdp {
    private const val ADDRESS = "239.255.255.250"
    private const val PORT = 1900
    private const val BUFFER = 2048
    private const val RECEIVE_SLICE_MS = 250

    fun searchMessage(target: String = "ssdp:all", maxWaitSeconds: Int = 2): String = buildString {
        append("M-SEARCH * HTTP/1.1\r\n")
        append("HOST: $ADDRESS:$PORT\r\n")
        append("MAN: \"ssdp:discover\"\r\n")
        append("MX: $maxWaitSeconds\r\n")
        append("ST: $target\r\n")
        append("\r\n")
    }

    /** Parses an SSDP reply; returns null for anything that is not a 200 response. */
    fun parse(payload: String, from: String): SsdpResponse? {
        val lines = payload.split("\r\n", "\n")
        if (lines.firstOrNull()?.startsWith("HTTP/1.1 200") != true) return null
        val headers = lines.drop(1).mapNotNull { line ->
            val colon = line.indexOf(':')
            if (colon <= 0) null else line.substring(0, colon).trim().uppercase() to line.substring(colon + 1).trim()
        }.toMap()
        return SsdpResponse(
            host = from,
            location = headers["LOCATION"],
            server = headers["SERVER"],
            searchTarget = headers["ST"],
            usn = headers["USN"],
        )
    }

    /**
     * Sends M-SEARCH twice (UDP is lossy) and emits each distinct responding host until [timeout]. The caller must
     * hold a Wi-Fi multicast lock on Android.
     */
    fun search(timeout: Duration = 3.seconds): Flow<SsdpResponse> = flow {
        DatagramSocket(null).use { socket ->
            socket.reuseAddress = true
            socket.bind(InetSocketAddress(0))
            socket.soTimeout = RECEIVE_SLICE_MS
            val message = searchMessage().toByteArray()
            val group = InetAddress.getByName(ADDRESS)
            repeat(2) { socket.send(DatagramPacket(message, message.size, group, PORT)) }

            val seen = mutableSetOf<String>()
            val buffer = ByteArray(BUFFER)
            val start = TimeSource.Monotonic.markNow()
            while (start.elapsedNow() < timeout) {
                val packet = DatagramPacket(buffer, buffer.size)
                try {
                    socket.receive(packet)
                } catch (_: SocketTimeoutException) {
                    continue
                }
                val host = packet.address.hostAddress
                val reply = parse(String(packet.data, 0, packet.length), host)
                if (reply != null && seen.add(host)) emit(reply)
            }
        }
    }.flowOn(Dispatchers.IO)
}
