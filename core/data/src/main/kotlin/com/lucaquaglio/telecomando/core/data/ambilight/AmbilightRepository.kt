package com.lucaquaglio.telecomando.core.data.ambilight

import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import com.lucaquaglio.telecomando.core.data.remote.CommandQueue
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.ambilight.AmbilightConfiguration
import com.lucaquaglio.telecomando.core.network.ambilight.ambilightConfiguration
import com.lucaquaglio.telecomando.core.network.ambilight.setAmbilightConfiguration
import com.lucaquaglio.telecomando.core.network.ambilight.setAmbilightPower
import com.lucaquaglio.telecomando.core.network.getOrNull
import com.lucaquaglio.telecomando.core.network.settings.setSliderValue
import com.lucaquaglio.telecomando.core.network.settings.settingNode
import com.lucaquaglio.telecomando.core.network.settings.sliderValue
import javax.inject.Inject
import javax.inject.Singleton

/** Ambilight of the current TV, always as the TV reports it. */
interface AmbilightRepository {
    /** The current mode, or null if it can't be read. */
    suspend fun mode(): AmbilightMode?

    /** Switch to [mode], turning Ambilight on if needed. True once the TV reports that mode. */
    suspend fun setMode(mode: AmbilightMode): Boolean

    /** Brightness within [BRIGHTNESS], or null if it can't be read. The TV can take seconds to answer. */
    suspend fun brightness(): Int?

    /** True if the TV accepted [value], which is kept within [BRIGHTNESS]. */
    suspend fun setBrightness(value: Int): Boolean

    companion object {
        val BRIGHTNESS = 0..10
    }
}

@Singleton
class ConnectionAmbilightRepository internal constructor(
    private val commands: CommandQueue,
    private val client: () -> JointSpaceClient?,
) : AmbilightRepository {
    @Inject
    internal constructor(commands: CommandQueue, connection: TvConnection) : this(commands, connection::client)

    /** The brightness setting's id on that client's TV, null if it has none. Looking it up twice is harmless. */
    @Volatile
    private var brightnessNode: Pair<JointSpaceClient, Int?>? = null

    override suspend fun mode(): AmbilightMode? = client()?.mode()

    override suspend fun setMode(mode: AmbilightMode): Boolean = commands.inOrder {
        val tv = client() ?: return@inOrder false
        val wanted = mode.toConfiguration()
        when {
            wanted != null -> tv.show(wanted)
            mode == AmbilightMode.Off -> tv.setAmbilightPower(on = false)
            else -> return@inOrder false
        }
        tv.mode() == mode
    }

    private suspend fun JointSpaceClient.show(wanted: AmbilightConfiguration) {
        val accepted = setAmbilightConfiguration(wanted) is TvResult.Success
        if (accepted && mode() == AmbilightMode.Off) {
            // Power on picks a style of the TV's own, so the wanted one has to follow it.
            setAmbilightPower(on = true)
            setAmbilightConfiguration(wanted)
        }
    }

    override suspend fun brightness(): Int? {
        val tv = client() ?: return null
        return tv.brightnessNode()?.let { tv.sliderValue(it).getOrNull() }
    }

    override suspend fun setBrightness(value: Int): Boolean = commands.inOrder {
        val tv = client() ?: return@inOrder false
        val node = tv.brightnessNode() ?: return@inOrder false
        tv.setSliderValue(node, value.coerceIn(AmbilightRepository.BRIGHTNESS)) is TvResult.Success
    }

    private suspend fun JointSpaceClient.mode() = ambilightConfiguration().getOrNull()?.toMode()

    private suspend fun JointSpaceClient.brightnessNode(): Int? {
        val kept = brightnessNode?.takeIf { it.first === this }
        if (kept != null) return kept.second
        // "No such setting" is kept too; only a failed lookup is tried again.
        val lookup = settingNode("ambilight_brightness")
        if (lookup is TvResult.Success) brightnessNode = this to lookup.value
        return lookup.getOrNull()
    }
}
