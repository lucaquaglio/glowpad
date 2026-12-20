package com.lucaquaglio.glowpad.core.data.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.lucaquaglio.glowpad.core.model.DiscoverySource
import com.lucaquaglio.glowpad.core.network.discovery.Ssdp
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.Inet4Address
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor
import javax.inject.Inject
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

/** The devices that say they may be a TV. Some are missed: not every network lets through the multicast they use. */
internal fun interface TvAnnouncements {
    fun hosts(): Flow<Pair<String, DiscoverySource>>
}

/** mDNS (NsdManager) and SSDP in parallel. */
internal class NetworkTvAnnouncements @Inject constructor(@ApplicationContext private val context: Context) :
    TvAnnouncements {

    override fun hosts(): Flow<Pair<String, DiscoverySource>> = flow {
        val lock = multicastLock()
        try {
            // Each transport swallows its own failure (no Wi-Fi, permission), so one failing can't stop the others.
            emitAll(
                merge(
                    *SERVICE_TYPES.map { type ->
                        mdnsHosts(type).map { it to DiscoverySource.Mdns }.catch {}
                    }.toTypedArray(),
                    Ssdp.search().map { it.host to DiscoverySource.Ssdp }.catch {},
                ),
            )
        } finally {
            // Runs on the search timeout, on navigation and on restart alike.
            lock?.release()
        }
    }

    private fun multicastLock(): WifiManager.MulticastLock? {
        val wifi = context.applicationContext.getSystemService(WifiManager::class.java) ?: return null
        return wifi.createMulticastLock("glowpad-discovery").apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun mdnsHosts(serviceType: String): Flow<String> = callbackFlow {
        val nsd = context.getSystemService(NsdManager::class.java)
        if (nsd == null) {
            close()
            return@callbackFlow
        }
        val pending = ConcurrentHashMap.newKeySet<Any>()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onServiceFound(service: NsdServiceInfo) {
                resolve(nsd, service, pending) { host -> trySend(host) }
            }

            override fun onDiscoveryStarted(serviceType: String) = Unit

            override fun onServiceLost(service: NsdServiceInfo) = Unit

            override fun onDiscoveryStopped(serviceType: String) = Unit

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                close()
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
        }
        nsd.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
        awaitClose {
            stopQuietly { nsd.stopServiceDiscovery(listener) }
            // Callbacks still waiting for a resolution would stay registered after the search.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                pending.forEach { callback ->
                    stopQuietly { nsd.unregisterServiceInfoCallback(callback as NsdManager.ServiceInfoCallback) }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun resolve(nsd: NsdManager, service: NsdServiceInfo, pending: MutableSet<Any>, onHost: (String) -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val callback = object : NsdManager.ServiceInfoCallback {
                override fun onServiceUpdated(info: NsdServiceInfo) {
                    // TvEndpoint builds URLs for IPv4 hosts; the TV always has one on a home network.
                    // It may come in a later update than the IPv6 ones, so keep listening until it does.
                    val host = info.hostAddresses.firstOrNull { it is Inet4Address }?.hostAddress ?: return
                    onHost(host)
                    if (pending.remove(this)) stopQuietly { nsd.unregisterServiceInfoCallback(this) }
                }

                override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {
                    pending.remove(this)
                }

                override fun onServiceLost() = Unit

                override fun onServiceInfoCallbackUnregistered() = Unit
            }
            pending.add(callback)
            nsd.registerServiceInfoCallback(service, DIRECT, callback)
        } else {
            nsd.resolveService(
                service,
                object : NsdManager.ResolveListener {
                    override fun onServiceResolved(info: NsdServiceInfo) {
                        (info.host as? Inet4Address)?.hostAddress?.let(onHost)
                    }

                    override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) = Unit
                },
            )
        }
    }

    /** NsdManager throws IllegalArgumentException when a listener was already unregistered. */
    private inline fun stopQuietly(block: () -> Unit) {
        try {
            block()
        } catch (_: IllegalArgumentException) {
            // Already stopped.
        }
    }

    private companion object {
        /**
         * Runs callbacks on NsdManager's own thread; they only pass an address on. Android still delivers some after
         * the search has stopped, and an executor that was shut down by then would crash the app.
         */
        val DIRECT = Executor { it.run() }

        /**
         * The WI-04 spike on a 65OLED803 saw `_philipstv_s_rpc` and `_androidtvremote2` answer within 10 ms;
         * `_philipstv_rpc` (older, HTTP-only sets) did not answer but costs nothing to ask.
         */
        val SERVICE_TYPES = listOf("_philipstv_s_rpc._tcp.", "_androidtvremote2._tcp.", "_philipstv_rpc._tcp.")
    }
}
