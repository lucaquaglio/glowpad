package com.lucaquaglio.telecomando.core.data.discovery

import com.lucaquaglio.telecomando.core.model.DiscoveredTv
import com.lucaquaglio.telecomando.core.model.DiscoverySource
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch

/**
 * Listens to what TVs announce and, a little later, also tries every address of the network, because announcements
 * don't get through everywhere. Every candidate host is confirmed with [TvProbe] so only real Philips TVs reach the
 * list, named by their model.
 */
@Singleton
internal class NetworkTvDiscovery @Inject constructor(
    private val announcements: TvAnnouncements,
    private val scan: LanScan,
    private val probe: TvProbe,
) : TvDiscovery {

    override fun discover(): Flow<List<DiscoveredTv>> = channelFlow {
        val found = ConcurrentHashMap<String, DiscoveredTv>()
        val probing = ConcurrentHashMap.newKeySet<String>()
        val candidates = merge(
            announcements.hosts(),
            scan.hosts().map { it to DiscoverySource.Scan }.onStart { delay(SCAN_DELAY) },
        )

        send(emptyList())
        candidates.collect { (host, source) ->
            if (!probing.add(host)) return@collect
            launch {
                // Twice: each host comes up once per search, and one slow answer would hide the TV until the next.
                val tv = probe.probe(host, source) ?: probe.probe(host, source) ?: return@launch
                if (found.putIfAbsent(host, tv) == null) send(found.values.sortedBy { it.name })
            }
        }
        awaitCancellation()
    }

    override suspend fun probe(host: String): DiscoveredTv? = probe.probe(host.trim(), DiscoverySource.Manual)

    private companion object {
        /** Where announcements work, the TV is found well before this. */
        val SCAN_DELAY = 2.seconds
    }
}
