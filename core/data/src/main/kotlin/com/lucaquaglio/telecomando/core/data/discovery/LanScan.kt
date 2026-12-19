package com.lucaquaglio.telecomando.core.data.discovery

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkAddress
import android.net.NetworkCapabilities
import com.lucaquaglio.telecomando.core.network.TvEndpoint
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch

/** Finds devices without their help: whoever accepts a connection on the port that Philips Android TVs use. */
internal fun interface LanScan {
    fun hosts(): Flow<String>
}

internal class SocketLanScan @Inject constructor(@ApplicationContext private val context: Context) : LanScan {
    private val dispatcher = Dispatchers.IO.limitedParallelism(PARALLEL)

    override fun hosts(): Flow<String> = channelFlow {
        ownAddresses().flatMap { neighbours(it.address as Inet4Address, it.prefixLength) }.distinct().forEach { host ->
            launch(dispatcher) { if (accepts(host)) send(host) }
        }
    }

    /**
     * This phone's addresses on the network that its connections use, if that is Wi-Fi or cable. Otherwise nothing is
     * searched: the questions would leave through mobile data or a VPN, as would every command to a TV found elsewhere.
     */
    private fun ownAddresses(): List<LinkAddress> {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val network = connectivity?.activeNetwork
            ?.takeIf { connectivity.getNetworkCapabilities(it)?.isLocal() == true }
            ?: return emptyList()
        return connectivity.getLinkProperties(network)?.linkAddresses.orEmpty().filter { it.address is Inet4Address }
    }

    private fun NetworkCapabilities.isLocal() = !hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
        (hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))

    private fun accepts(host: String): Boolean = try {
        Socket().use { it.connect(InetSocketAddress(host, TvEndpoint.HTTPS_PORT), CONNECT_MILLIS) }
        true
    } catch (_: IOException) {
        false
    }

    private companion object {
        const val PARALLEL = 64
        const val CONNECT_MILLIS = 1_000
    }
}

/** Of a network larger than this only the 256 addresses around the phone are searched. */
private const val LARGEST_SEARCHED = 24

/** The other addresses that a device can have in the part of the network around [own]. */
internal fun neighbours(own: Inet4Address, prefixLength: Int): List<String> {
    val address = ByteBuffer.wrap(own.address).int
    val hostBits = (1L shl (Int.SIZE_BITS - prefixLength)).toInt() - 1
    // The first address of the network is its name and the last one its broadcast.
    val reserved = setOf(address and hostBits.inv(), address or hostBits)
    val size = 1 shl (Int.SIZE_BITS - prefixLength.coerceAtLeast(LARGEST_SEARCHED))
    val first = address and -size
    return (0 until size).map { first + it }.filter { it != address && it !in reserved }.map { host ->
        InetAddress.getByAddress(ByteBuffer.allocate(Int.SIZE_BYTES).putInt(host).array()).hostAddress.orEmpty()
    }
}
