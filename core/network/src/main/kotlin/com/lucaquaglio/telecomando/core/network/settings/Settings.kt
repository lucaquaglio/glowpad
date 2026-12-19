package com.lucaquaglio.telecomando.core.network.settings

import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

@Serializable
internal data class SettingQuery(val nodes: List<Node>) {
    @Serializable
    data class Node(val nodeid: Int)
}

@Serializable
internal data class SettingValues(val values: List<Entry> = emptyList()) {
    @Serializable
    data class Entry(val value: Value)

    @Serializable
    data class Value(
        @SerialName("Nodeid") val nodeId: Int,
        @SerialName("Controllable") val controllable: Boolean = true,
        @SerialName("Available") val available: Boolean = true,
        val data: Data = Data(),
    )

    @Serializable
    data class Data(val value: Int? = null)
}

/**
 * The id of the TV menu setting called [context], e.g. `ambilight_brightness`, or null if this TV has none. Ids change
 * with the firmware and names don't. `GET menuitems/settings/structure` is 80 kB on the 65OLED803, so keep the id.
 */
suspend fun JointSpaceClient.settingNode(context: String): TvResult<Int?> =
    get<JsonElement>("menuitems/settings/structure").map { it.findNode(context) }

/** `POST menuitems/settings/current`: a slider's value. The first answer after a while can take seconds. */
suspend fun JointSpaceClient.sliderValue(node: Int): TvResult<Int?> = postForResult<SettingQuery, SettingValues>(
    "menuitems/settings/current",
    SettingQuery(listOf(SettingQuery.Node(node))),
).map { answer -> answer.values.firstOrNull { it.value.nodeId == node }?.value?.data?.value }

/** `POST menuitems/settings/update`. */
suspend fun JointSpaceClient.setSliderValue(node: Int, value: Int): TvResult<Unit> = post(
    "menuitems/settings/update",
    SettingValues(listOf(SettingValues.Entry(SettingValues.Value(node, data = SettingValues.Data(value))))),
)

private fun JsonElement.findNode(context: String): Int? = when (this) {
    is JsonArray -> firstNotNullOfOrNull { it.findNode(context) }
    is JsonObject ->
        (get("node_id") as? JsonPrimitive)?.intOrNull
            ?.takeIf { (get("context") as? JsonPrimitive)?.contentOrNull == context }
            ?: values.firstNotNullOfOrNull { it.findNode(context) }
    is JsonPrimitive -> null
}
