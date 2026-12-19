package com.lucaquaglio.telecomando.core.network.app

import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.map
import kotlinx.serialization.Serializable

/** An app installed on the TV, with the intent that opens it. */
@Serializable
data class TvApp(val label: String = "", val intent: TvIntent)

/** An Android intent in JointSPACE's shape; sent back to the TV exactly as it listed it. */
@Serializable
data class TvIntent(val component: TvComponent, val action: String = "empty", val extras: Map<String, String>? = null)

@Serializable
data class TvComponent(val packageName: String, val className: String)

@Serializable
internal data class ApplicationsBody(val applications: List<TvApp> = emptyList())

@Serializable
internal data class LaunchBody(val intent: TvIntent)

/** `GET applications`: every app the TV can open. Slow (about 860 ms on the 65OLED803), so keep the answer. */
suspend fun JointSpaceClient.applications(): TvResult<List<TvApp>> =
    get<ApplicationsBody>("applications").map { it.applications }

/** `POST activities/launch`: brings the app to the front on the TV. */
suspend fun JointSpaceClient.launch(intent: TvIntent): TvResult<Unit> = post("activities/launch", LaunchBody(intent))
