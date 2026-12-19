package com.lucaquaglio.telecomando.core.network.audio

import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvResult
import kotlinx.serialization.Serializable

/** What `GET audio/volume` says. The 65OLED803 goes from 0 to 60. */
@Serializable
data class TvVolume(val current: Int, val muted: Boolean = false)

/** `GET audio/volume`: about 40 ms on the 65OLED803. */
suspend fun JointSpaceClient.volume(): TvResult<TvVolume> = get("audio/volume")
