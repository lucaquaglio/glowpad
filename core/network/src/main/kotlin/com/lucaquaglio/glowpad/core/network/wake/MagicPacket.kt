package com.lucaquaglio.glowpad.core.network.wake

import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Wake-on-LAN: six `0xFF` bytes, then the target's hardware address sixteen times, sent as UDP to the whole local
 * network. A TV in standby with its network card still listening ("Accendi con Wi-Fi (WoWLAN)" on Philips) switches
 * on when it sees one addressed to it.
 */
object MagicPacket {
    private const val MAC_BYTES = 6
    private const val REPEATS = 16
    private val PORTS = listOf(9, 7)
    private val MAC = Regex("^[0-9a-f]{2}([:-]?[0-9a-f]{2}){5}$")

    /** [mac] in the `aa:bb:cc:dd:ee:ff` form, or null if it isn't a usable hardware address. */
    fun normalize(mac: String): String? {
        val trimmed = mac.trim().lowercase()
        val hex = trimmed.filter { it.isLetterOrDigit() }
        val usable = MAC.matches(trimmed) && hex.any { it != '0' } && hex.any { it != 'f' }
        return if (usable) hex.chunked(2).joinToString(":") else null
    }

    /** The packet for [mac], which must be [normalize]d. */
    fun of(mac: String): ByteArray {
        val address = mac.split(':').map { it.toInt(16).toByte() }
        require(address.size == MAC_BYTES) { "Not a hardware address: $mac" }
        return ByteArray(MAC_BYTES) { 0xFF.toByte() } + List(REPEATS) { address }.flatten()
    }

    /**
     * Sends a packet for each of [macs] to every IPv4 broadcast address of the phone's networks, and straight to
     * [host], the TV's last address, which a router may still know. True if at least one went out.
     */
    suspend fun send(macs: List<String>, host: String): Boolean = withContext(Dispatchers.IO) {
        val targets = (broadcastAddresses() + listOfNotNull(resolve(host))).distinct()
        val packets = macs.map(::of).flatMap { packet ->
            targets.flatMap { target -> PORTS.map { port -> DatagramPacket(packet, packet.size, target, port) } }
        }
        // The socket itself may fail too, for instance without network access: that is a wake that didn't go out.
        guarded(false) {
            DatagramSocket().use { socket ->
                socket.broadcast = true
                packets.map { packet -> guarded(false) { socket.send(packet).let { true } } }.any { it }
            }
        }
    }

    private inline fun <T> guarded(fallback: T, block: () -> T): T = try {
        block()
    } catch (_: IOException) {
        fallback
    } catch (_: SecurityException) {
        fallback
    }

    private fun resolve(host: String): InetAddress? = try {
        InetAddress.getByName(host).takeIf { it is Inet4Address }
    } catch (_: IOException) {
        null
    }

    private fun broadcastAddresses(): List<InetAddress> {
        val subnets = try {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.interfaceAddresses }
                .mapNotNull { it.broadcast }
        } catch (_: IOException) {
            emptyList()
        }
        return subnets + InetAddress.getByAddress(byteArrayOf(-1, -1, -1, -1))
    }
}
