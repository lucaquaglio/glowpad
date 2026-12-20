package com.lucaquaglio.glowpad.core.network.wake

import com.lucaquaglio.glowpad.core.network.JointSpaceClient
import com.lucaquaglio.glowpad.core.network.TvResult
import com.lucaquaglio.glowpad.core.network.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One entry of `GET network/devices`: the TV's wired and Wi-Fi adapters. */
@Serializable
internal data class NetworkDevice(
    @SerialName("type") val type: String? = null,
    @SerialName("mac") val mac: String? = null,
)

/**
 * `GET network/devices`: the hardware addresses of the TV's network adapters, wired first, in the `aa:bb:cc:dd:ee:ff`
 * form. They are what a Wake-on-LAN packet is addressed to, and the phone can't read them anywhere else: Android
 * hides its ARP table from apps.
 */
suspend fun JointSpaceClient.macAddresses(): TvResult<List<String>> = get<List<NetworkDevice>>("network/devices")
    .map { devices ->
        devices.sortedBy { it.type?.contains("wifi", ignoreCase = true) == true }
            .mapNotNull { it.mac?.let(MagicPacket::normalize) }
            .distinct()
    }
