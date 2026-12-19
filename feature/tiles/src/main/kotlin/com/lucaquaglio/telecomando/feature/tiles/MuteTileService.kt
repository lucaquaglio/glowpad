package com.lucaquaglio.telecomando.feature.tiles

import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.connection.firstAnswer
import com.lucaquaglio.telecomando.core.data.remote.KeySender
import com.lucaquaglio.telecomando.core.data.remote.TvLiveValues
import com.lucaquaglio.telecomando.core.network.input.TvKey
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Mutes the TV, or gives it its sound back. */
@AndroidEntryPoint
class MuteTileService : TvTileService() {
    @Inject lateinit var live: TvLiveValues

    @Inject lateinit var keys: KeySender

    override fun looks(): Flow<TileLook> =
        combine(connection.state, live.values, access.granted) { state, values, granted ->
            muteLook(state, values.volume?.muted, granted)
        }

    override suspend fun onTap() {
        if (connection.state.firstAnswer() !is ConnectionState.Connected) return
        keys.press(TvKey.Mute)
        live.refresh()
    }
}
