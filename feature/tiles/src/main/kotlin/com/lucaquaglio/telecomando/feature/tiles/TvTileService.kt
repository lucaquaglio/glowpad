package com.lucaquaglio.telecomando.feature.tiles

import android.os.Build
import android.service.quicksettings.TileService
import com.lucaquaglio.telecomando.core.data.connection.BackgroundAccess
import com.lucaquaglio.telecomando.core.data.connection.ConnectionScope
import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * A tile that follows the TV while the panel is open, so the heartbeat runs only then. When the app hasn't been on
 * screen for a while, it can do so only after the first tap (see [BackgroundAccess]). It never asks to unlock the
 * phone: like a remote left on the table, it works for whoever holds it.
 */
abstract class TvTileService : TileService() {
    /** Outlives the service, which Android may destroy as soon as the panel closes after a tap. */
    @Inject
    @ConnectionScope
    lateinit var scope: CoroutineScope

    @Inject lateinit var access: BackgroundAccess

    @Inject lateinit var connection: TvConnection

    private var following: Job? = null

    internal abstract fun looks(): Flow<TileLook>

    protected abstract suspend fun onTap()

    override fun onStartListening() {
        following?.cancel()
        following = scope.launch(Dispatchers.Main.immediate) { access.keep { looks().collect(::show) } }
    }

    override fun onStopListening() {
        following?.cancel()
    }

    override fun onDestroy() {
        following?.cancel()
        super.onDestroy()
    }

    override fun onClick() {
        scope.launch {
            access.request {
                connection.retry()
                onTap()
            }
        }
    }

    private fun show(look: TileLook) {
        val tile = qsTile ?: return
        tile.state = look.state
        val subtitle = getString(look.subtitle)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) tile.subtitle = subtitle
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) tile.stateDescription = subtitle
        tile.updateTile()
    }
}
