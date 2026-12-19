package com.lucaquaglio.telecomando.core.data.discovery

import android.util.Log
import com.lucaquaglio.telecomando.core.model.DiscoveredTv
import com.lucaquaglio.telecomando.core.model.DiscoverySource
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.JointSpaceClientFactory
import com.lucaquaglio.telecomando.core.network.TvEndpoint
import com.lucaquaglio.telecomando.core.network.TvResult
import javax.inject.Inject

/** Asks a host for `GET /6/system`, which Philips TVs answer without credentials. */
class TvProbe @Inject constructor() {
    suspend fun probe(host: String, source: DiscoverySource): DiscoveredTv? {
        // A host the user typed deserves more patience than one of many discovery hits: a TV waking from standby,
        // or a slow phone doing its first TLS handshake, can take several seconds.
        val timeouts = if (source == DiscoverySource.Manual) MANUAL_TIMEOUTS else DISCOVERY_TIMEOUTS
        val client = JointSpaceClientFactory.create(
            endpoint = TvEndpoint(host),
            credentials = { null },
            // Not paired yet: accept whatever certificate the TV shows, we only read its name.
            pinnedCertificateSha256 = null,
            timeouts = timeouts,
        )
        return client.use { tv ->
            when (val result = tv.system()) {
                // Any JSON decodes into JointSpaceSystem; only an API version proves it's JointSPACE.
                is TvResult.Success if result.value.apiVersion == null -> null
                is TvResult.Success -> DiscoveredTv(
                    host = host,
                    name = displayName(result.value.name, host),
                    source = source,
                    supported = result.value.needsPairing,
                )
                is TvResult.Failure -> {
                    Log.d(TAG, "No Philips TV at $host: ${result.error}")
                    null
                }
            }
        }
    }

    companion object {
        private const val TAG = "TvProbe"
        private val DISCOVERY_TIMEOUTS = JointSpaceClient.Timeouts(connectMillis = 1_500, requestMillis = 2_500)
        private val MANUAL_TIMEOUTS = JointSpaceClient.Timeouts(connectMillis = 5_000, requestMillis = 10_000)

        /** "65OLED803/12" becomes "Philips 65OLED803". */
        fun displayName(raw: String?, host: String): String {
            val model = raw?.substringBefore('/')?.trim().orEmpty()
            return when {
                model.isEmpty() -> "Philips TV ($host)"
                model.startsWith("Philips", ignoreCase = true) -> model
                else -> "Philips $model"
            }
        }
    }
}
