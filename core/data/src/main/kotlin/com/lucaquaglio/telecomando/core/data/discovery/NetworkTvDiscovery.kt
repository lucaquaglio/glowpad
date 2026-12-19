package com.lucaquaglio.telecomando.core.data.discovery

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import com.lucaquaglio.telecomando.core.model.DiscoveredTv
import com.lucaquaglio.telecomando.core.model.DiscoverySource
import com.lucaquaglio.telecomando.core.network.discovery.Ssdp
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

/**
 * mDNS (NsdManager) and SSDP in parallel. Every candidate host is confirmed with [TvProbe] so only real Philips
 * TVs reach the list, named by their model.
 */
@Singleton
class NetworkTvDiscovery @Inject constructor(
    @ApplicationContext private val context: Context,
    private val probe: TvProbe,
) : TvDiscovery {

    override fun discover(): Flow<List<DiscoveredTv>> = channelFlow {
        val lock = multicastLock()
        val found = ConcurrentHashMap<String, DiscoveredTv>()
        val candidates = merge(
            *SERVICE_TYPES.map { type -> mdnsHosts(type).map { it to DiscoverySource.Mdns } }.toTypedArray(),
            Ssdp.search().map { it.host to DiscoverySource.Ssdp },
        ).catch { /* A transport failing (no Wi-Fi, permission) must not stop the others. */ }

        send(emptyList())
        candidates.collect { (host, source) ->
            if (found.containsKey(host)) return@collect
            launch {
                val tv = probe.probe(host, source) ?: return@launch
                if (found.putIfAbsent(host, tv) == null) send(found.values.sortedBy { it.name })
            }
        }
        awaitClose { lock?.release() }
    }

    override suspend fun probe(host: String): DiscoveredTv? = probe.probe(host.trim(), DiscoverySource.Manual)

    private fun multicastLock(): WifiManager.MulticastLock? {
        val wifi = context.applicationContext.getSystemService(WifiManager::class.java) ?: return null
        return wifi.createMulticastLock("telecomando-discovery").apply {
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
        val resolveExecutor = Executors.newSingleThreadExecutor()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onServiceFound(service: NsdServiceInfo) {
                resolve(nsd, service, resolveExecutor) { host -> trySend(host) }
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
            resolveExecutor.shutdown()
        }
    }

    @Suppress("DEPRECATION")
    private fun resolve(
        nsd: NsdManager,
        service: NsdServiceInfo,
        executor: java.util.concurrent.Executor,
        onHost: (String) -> Unit,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            nsd.registerServiceInfoCallback(
                service,
                executor,
                object : NsdManager.ServiceInfoCallback {
                    override fun onServiceUpdated(info: NsdServiceInfo) {
                        info.hostAddresses.firstOrNull()?.hostAddress?.let(onHost)
                        stopQuietly { nsd.unregisterServiceInfoCallback(this) }
                    }

                    override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) = Unit

                    override fun onServiceLost() = Unit

                    override fun onServiceInfoCallbackUnregistered() = Unit
                },
            )
        } else {
            nsd.resolveService(
                service,
                object : NsdManager.ResolveListener {
                    override fun onServiceResolved(info: NsdServiceInfo) {
                        info.host?.hostAddress?.let(onHost)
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
        /** Philips JointSPACE and Android TV remote services; the WI-04 spike confirms which the 65OLED803 uses. */
        val SERVICE_TYPES = listOf("_philipstv_s_rpc._tcp.", "_philipstv_rpc._tcp.", "_androidtvremote2._tcp.")
    }
}
