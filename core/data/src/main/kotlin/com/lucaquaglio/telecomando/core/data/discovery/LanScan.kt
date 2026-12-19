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

    /** This phone's addresses on Wi-Fi or cable, never on mobile data or a VPN. */
    @Suppress("DEPRECATION")
    private fun ownAddresses(): List<LinkAddress> {
        val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return emptyList()
        return connectivity.allNetworks
            .filter { connectivity.getNetworkCapabilities(it)?.isLocal() == true }
            .flatMap { connectivity.getLinkProperties(it)?.linkAddresses.orEmpty() }
            .filter { it.address is Inet4Address }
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

/** The smallest network that is searched whole: at most 254 addresses, also when the network is larger. */
private const val SMALLEST_PREFIX = 24

/** The other addresses in the part of the network around [own]. */
internal fun neighbours(own: Inet4Address, prefixLength: Int): List<String> {
    val size = 1 shl (Int.SIZE_BITS - prefixLength.coerceIn(SMALLEST_PREFIX, Int.SIZE_BITS))
    val address = ByteBuffer.wrap(own.address).int
    val network = address and -size
    // The first address names the network and the last one is its broadcast.
    return (1 until size - 1).map { network + it }.filter { it != address }.map { host ->
        InetAddress.getByAddress(ByteBuffer.allocate(Int.SIZE_BYTES).putInt(host).array()).hostAddress.orEmpty()
    }
}
