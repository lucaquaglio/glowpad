package com.lucaquaglio.telecomando.feature.tiles

import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import com.lucaquaglio.telecomando.core.data.remote.KeySender
import com.lucaquaglio.telecomando.core.data.remote.TvLiveValues
import com.lucaquaglio.telecomando.core.network.input.TvKey
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Mutes the TV, or gives it its sound back. */
@AndroidEntryPoint
class MuteTileService : TvTileService() {
    @Inject lateinit var connection: TvConnection

    @Inject lateinit var live: TvLiveValues

    @Inject lateinit var keys: KeySender

    override fun looks(): Flow<TileLook> =
        combine(connection.state, live.values) { state, values -> muteLook(state, values.volume?.muted) }

    override suspend fun onTap() {
        // The tap may be what started the app: wait for the TV's first answer.
        withTimeoutOrNull(FIRST_ANSWER) { connection.state.first { it is ConnectionState.Connected } } ?: return
        keys.press(TvKey.Mute)
        live.refresh()
    }

    private companion object {
        val FIRST_ANSWER = 5.seconds
    }
}
