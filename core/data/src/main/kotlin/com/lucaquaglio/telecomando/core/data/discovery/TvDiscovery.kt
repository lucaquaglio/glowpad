package com.lucaquaglio.telecomando.core.data.discovery

import com.lucaquaglio.telecomando.core.model.DiscoveredTv
import kotlinx.coroutines.flow.Flow

/** Finds Philips TVs on the local network. */
interface TvDiscovery {
    /** Emits the growing list of TVs found by mDNS and SSDP; collection stops the search. */
    fun discover(): Flow<List<DiscoveredTv>>

    /** Checks whether a Philips Android TV answers at [host] (manual IP entry). */
    suspend fun probe(host: String): DiscoveredTv?
}
