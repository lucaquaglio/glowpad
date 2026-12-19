package com.lucaquaglio.telecomando.feature.widget

import android.content.Context
import androidx.annotation.StringRes
import androidx.glance.appwidget.updateAll
import com.lucaquaglio.telecomando.core.data.connection.BackgroundAccess
import com.lucaquaglio.telecomando.core.data.connection.ConnectionScope
import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import com.lucaquaglio.telecomando.core.data.store.PairingStore
import com.lucaquaglio.telecomando.core.model.PairedTv
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** The line under the TV's name: what the last tap did. */
internal data class WidgetStatus(@StringRes val text: Int, val number: Int? = null)

internal fun QuickResult.status(): WidgetStatus = when (this) {
    QuickResult.TvOn -> WidgetStatus(R.string.widget_tv_on)
    QuickResult.TvOff -> WidgetStatus(R.string.widget_tv_off)
    is QuickResult.Volume -> WidgetStatus(R.string.widget_volume, value)
    QuickResult.Muted -> WidgetStatus(R.string.widget_muted)
    QuickResult.Sent -> WidgetStatus(R.string.widget_sent)
    QuickResult.AmbilightOn -> WidgetStatus(R.string.widget_ambilight_on)
    QuickResult.AmbilightOff -> WidgetStatus(R.string.widget_ambilight_off)
    QuickResult.NotConnected -> WidgetStatus(R.string.widget_not_connected)
    QuickResult.Failed -> WidgetStatus(R.string.widget_failed)
}

/**
 * Runs the widget's taps. A widget can't follow the TV all day, so it shows only what the last tap did, and only for
 * [SHOWN_FOR]: after that it might no longer be true.
 */
@Singleton
internal class WidgetCommands @Inject constructor(
    @ApplicationContext private val context: Context,
    private val access: BackgroundAccess,
    private val connection: TvConnection,
    private val remote: QuickRemote,
    @ConnectionScope private val scope: CoroutineScope,
    store: PairingStore,
) {
    val tv: Flow<PairedTv?> = store.currentTv

    private val _status = MutableStateFlow<WidgetStatus?>(null)
    val status: StateFlow<WidgetStatus?> = _status.asStateFlow()

    /** Outlives the broadcast that brought the tap. */
    fun run(command: QuickCommand) {
        val tapped = scope.async { connection.selected() }
        scope.launch {
            access.request {
                val tv = tapped.await() ?: return@request
                // Stays connected for a while, so that the next taps on volume are quick.
                val following = launch { connection.state.collect {} }
                show(WidgetStatus(R.string.widget_sending))
                val result = remote.run(command, tv, connection.check(tv)).status()
                show(result)
                delay(SHOWN_FOR)
                // Unless a newer tap has its own.
                if (_status.compareAndSet(result, null)) RemoteWidget().updateAll(context)
                following.cancel()
            }
        }
    }

    private suspend fun show(status: WidgetStatus) {
        _status.value = status
        RemoteWidget().updateAll(context)
    }

    private companion object {
        val SHOWN_FOR = 8.seconds
    }
}
