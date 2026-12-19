package com.lucaquaglio.telecomando.core.data.remote

import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import com.lucaquaglio.telecomando.core.model.PairedTv
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvError
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.input.TvKey
import com.lucaquaglio.telecomando.core.network.input.press
import javax.inject.Inject
import javax.inject.Singleton

/** Sends remote keys to the current TV. */
fun interface KeySender {
    suspend fun press(key: TvKey): TvResult<Unit>
}

/**
 * Sends keys one at a time, in the order they were pressed: three quick taps on Down must move the TV's focus
 * three times, not race each other. Goes through [TvConnection]'s client, so it reuses its pinned TLS connection.
 */
@Singleton
class ConnectionKeySender internal constructor(
    private val commands: CommandQueue,
    /** The TV leaves an HDMI input for a channel. */
    private val onChannelKey: () -> Unit = {},
    private val client: () -> JointSpaceClient?,
) : KeySender {
    @Inject
    internal constructor(commands: CommandQueue, inputs: ConnectionInputSelector, connection: TvConnection) :
        this(commands, inputs::leaveHdmi, connection::client)

    override suspend fun press(key: TvKey): TvResult<Unit> =
        commands.inOrder(client, TvResult.Failure(TvError.Offline)) { tv ->
            tv.press(key).also { if (it is TvResult.Success && key in channelKeys) onChannelKey() }
        }

    private companion object {
        val channelKeys = setOf(TvKey.ChannelUp, TvKey.ChannelDown)
    }
}

/**
 * Sends keys to one TV only, in the same queue as all the others. For a tap that has to wait for the TV to answer:
 * if the user switches to another TV meanwhile, the key is dropped.
 */
@Singleton
class TvKeySenders @Inject internal constructor(
    private val commands: CommandQueue,
    private val inputs: ConnectionInputSelector,
    private val connection: TvConnection,
) {
    fun of(tv: PairedTv): KeySender = ConnectionKeySender(commands, inputs::leaveHdmi) { connection.client(tv) }
}
