package com.lucaquaglio.telecomando.feature.remote

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import com.lucaquaglio.telecomando.core.data.remote.KeySender
import com.lucaquaglio.telecomando.core.data.remote.LiveValues
import com.lucaquaglio.telecomando.core.data.remote.TvLiveValues
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.input.TvKey
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/** What the last key press did; [id] grows with each press, so two equal outcomes still count as new. */
data class KeyFeedback(val key: TvKey, val sent: Boolean, val id: Long)

@HiltViewModel
class RemoteViewModel internal constructor(
    /** Observed with the screen's lifecycle, so the heartbeat stops when the app leaves the screen. */
    val connection: StateFlow<ConnectionState>,
    val live: StateFlow<LiveValues>,
    private val refreshLive: () -> Unit,
    private val keys: KeySender,
) : ViewModel() {
    @Inject
    constructor(connection: TvConnection, live: TvLiveValues, keys: KeySender) :
        this(connection.state, live.values, live::refresh, keys)

    private val _feedback = MutableStateFlow<KeyFeedback?>(null)
    val feedback: StateFlow<KeyFeedback?> = _feedback.asStateFlow()

    /** One event per failed press, consumed once: a rotation doesn't buzz again and quick failures aren't merged. */
    private val _failures = Channel<Unit>(Channel.BUFFERED)
    val failures: Flow<Unit> = _failures.receiveAsFlow()
    private var presses = 0L
    private var pending = 0

    fun press(key: TvKey) {
        val id = ++presses
        pending++
        viewModelScope.launch {
            val sent = keys.press(key) is TvResult.Success
            pending--
            _feedback.value = KeyFeedback(key, sent, id)
            if (!sent) _failures.send(Unit)
            if (sent && key in changesLiveValues) refreshLive()
        }
    }

    /**
     * A repeat from a key kept down. Android sends them faster than the TV answers, so one is skipped while a press
     * is still on its way: otherwise they would queue up and the volume would keep moving after the key is released.
     */
    fun repeat(key: TvKey) {
        if (pending == 0) press(key)
    }

    private companion object {
        val changesLiveValues =
            setOf(TvKey.VolumeUp, TvKey.VolumeDown, TvKey.Mute, TvKey.ChannelUp, TvKey.ChannelDown)
    }
}
