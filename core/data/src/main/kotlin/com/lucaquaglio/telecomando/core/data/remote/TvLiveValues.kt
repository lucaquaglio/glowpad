package com.lucaquaglio.telecomando.core.data.remote

import com.lucaquaglio.telecomando.core.data.connection.ConnectionScope
import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.app.currentActivity
import com.lucaquaglio.telecomando.core.network.audio.TvVolume
import com.lucaquaglio.telecomando.core.network.audio.volume
import com.lucaquaglio.telecomando.core.network.channel.TvChannel
import com.lucaquaglio.telecomando.core.network.channel.currentChannel
import com.lucaquaglio.telecomando.core.network.getOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withTimeoutOrNull

/** Each is null until the TV has said, and while it isn't connected. */
data class LiveValues(
    val volume: TvVolume? = null,
    val channel: TvChannel? = null,
    /** The package of the app in front. */
    val app: String? = null,
)

/**
 * Volume, channel and app as the TV reports them, never guessed by the app. While someone observes [values] and the TV
 * is connected, they are read every [INTERVAL], so changes made with the TV's own remote show up too, and at once
 * after [refresh].
 */
@Singleton
class TvLiveValues internal constructor(
    connection: Flow<ConnectionState>,
    private val client: () -> JointSpaceClient?,
    scope: CoroutineScope,
) {
    @Inject
    internal constructor(connection: TvConnection, @ConnectionScope scope: CoroutineScope) :
        this(connection.state, connection::client, scope)

    /** Conflated: a refresh asked for during a read starts another read right after it, which sees the change. */
    private val refreshes = Channel<Unit>(Channel.CONFLATED)

    val values: StateFlow<LiveValues> = connection
        .map { (it as? ConnectionState.Connected)?.tv?.id }
        .distinctUntilChanged()
        .flatMapLatest { if (it != null) poll() else flowOf(LiveValues()) }
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), LiveValues())

    /** Read again now, after a key that changes the volume or the channel. */
    fun refresh() {
        refreshes.trySend(Unit)
    }

    private fun poll(): Flow<LiveValues> = flow {
        var last = LiveValues()
        while (true) {
            // A failed read keeps the last value: if the TV is really gone, the connection state says so.
            client()?.volume()?.getOrNull()?.let { last = last.copy(volume = it) }
            emit(last)
            // Unlike a failed read, an answer without a channel clears it.
            (client()?.currentChannel() as? TvResult.Success)?.let { last = last.copy(channel = it.value) }
            emit(last)
            (client()?.currentActivity() as? TvResult.Success)?.let { last = last.copy(app = it.value?.packageName) }
            emit(last)
            withTimeoutOrNull(INTERVAL) { refreshes.receive() }
        }
    }

    companion object {
        val INTERVAL: Duration = 1.seconds
        private const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
