package com.lucaquaglio.glowpad.core.network.channel

import com.lucaquaglio.glowpad.core.network.JointSpaceClient
import com.lucaquaglio.glowpad.core.network.TvResult
import com.lucaquaglio.glowpad.core.network.map
import kotlinx.serialization.Serializable

/** A channel as the TV lists it: [preset] is the number the user knows it by, e.g. "1" for Rai 1. */
@Serializable
data class TvChannel(val preset: String, val name: String = "")

@Serializable
internal data class CurrentChannelBody(val channel: TvChannel? = null)

/**
 * `GET activities/tv`: the channel the tuner is on, or null if the TV names none. The 65OLED803 keeps answering
 * with the last channel while an app or the home screen is in front.
 */
suspend fun JointSpaceClient.currentChannel(): TvResult<TvChannel?> =
    get<CurrentChannelBody>("activities/tv").map { it.channel }
