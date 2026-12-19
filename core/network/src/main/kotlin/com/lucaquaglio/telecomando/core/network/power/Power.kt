package com.lucaquaglio.telecomando.core.network.power

import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** What `GET powerstate` says. A TV in deep standby doesn't answer at all, which shows up as offline. */
enum class PowerState {
    On,

    /** Screen off, network still up (the 65OLED803's "networked standby"). */
    Standby,

    /** A value this app doesn't know yet. */
    Unknown,
}

@Serializable
internal data class PowerStateBody(@SerialName("powerstate") val powerState: String? = null)

/** `GET powerstate`: cheap (about 180 ms on the 65OLED803), so it doubles as the connection heartbeat. */
suspend fun JointSpaceClient.powerState(): TvResult<PowerState> = get<PowerStateBody>("powerstate").map { body ->
    when (body.powerState?.lowercase()) {
        "on" -> PowerState.On
        "standby", "standbykeep" -> PowerState.Standby
        else -> PowerState.Unknown
    }
}
