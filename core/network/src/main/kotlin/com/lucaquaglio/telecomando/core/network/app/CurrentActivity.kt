package com.lucaquaglio.telecomando.core.network.app

import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.map
import kotlinx.serialization.Serializable

@Serializable
internal data class CurrentActivityBody(val component: TvComponent? = null)

/**
 * `GET activities/current`: the app in front on the TV, about 45 ms on the 65OLED803. Watching a channel and watching
 * an HDMI input are the same app (`org.droidtv.playtv`), and the TV doesn't say which input it shows.
 */
suspend fun JointSpaceClient.currentActivity(): TvResult<TvComponent?> =
    get<CurrentActivityBody>("activities/current").map { it.component }
