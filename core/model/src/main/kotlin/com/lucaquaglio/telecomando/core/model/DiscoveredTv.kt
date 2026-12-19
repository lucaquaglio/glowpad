package com.lucaquaglio.telecomando.core.model

/** A Philips TV found on the local network, before it is paired. */
data class DiscoveredTv(
    val host: String,
    val name: String,
    val source: DiscoverySource,
    /** Android TVs (2016+) need PIN pairing; older ones don't, and this app does not support them. */
    val supported: Boolean = true,
)

enum class DiscoverySource { Mdns, Ssdp, Scan, Manual }
