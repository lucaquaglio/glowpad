package com.lucaquaglio.telecomando.feature.remote

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import com.lucaquaglio.telecomando.core.data.remote.AppLaunch
import com.lucaquaglio.telecomando.core.data.remote.AppLauncher
import com.lucaquaglio.telecomando.core.data.remote.AppShortcut
import com.lucaquaglio.telecomando.core.data.remote.KeySender
import com.lucaquaglio.telecomando.core.data.remote.LiveValues
import com.lucaquaglio.telecomando.core.data.remote.NowPlaying
import com.lucaquaglio.telecomando.core.data.remote.TvLiveValues
import com.lucaquaglio.telecomando.core.data.remote.TvNowPlaying
import com.lucaquaglio.telecomando.core.network.TvError
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.input.TvKey
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** What the last tap did; [id] grows with each tap, so two equal outcomes still count as new. */
sealed interface RemoteFeedback {
    val sent: Boolean
    val id: Long
}

data class KeyFeedback(val key: TvKey, override val sent: Boolean, override val id: Long) : RemoteFeedback

data class AppFeedback(val app: AppShortcut, val result: AppLaunch, override val id: Long) : RemoteFeedback {
    override val sent get() = result == AppLaunch.Opened
}

@HiltViewModel
class RemoteViewModel internal constructor(
    /** Observed with the screen's lifecycle, so the heartbeat stops when the app leaves the screen. */
    val connection: StateFlow<ConnectionState>,
    val live: StateFlow<LiveValues>,
    nowPlaying: Flow<NowPlaying?>,
    private val refreshLive: () -> Unit,
    private val apps: AppLauncher,
    private val keys: KeySender,
) : ViewModel() {
    @Inject
    constructor(
        connection: TvConnection,
        live: TvLiveValues,
        nowPlaying: TvNowPlaying,
        apps: AppLauncher,
        keys: KeySender,
    ) : this(connection.state, live.values, nowPlaying.state, live::refresh, apps, keys)

    /** What's on the TV's screen, null when it can't be told. */
    val nowPlaying: StateFlow<NowPlaying?> =
        nowPlaying.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    private val _feedback = MutableStateFlow<RemoteFeedback?>(null)
    val feedback: StateFlow<RemoteFeedback?> = _feedback.asStateFlow()

    /** One event per failed tap, consumed once: a rotation doesn't buzz again and quick failures aren't merged. */
    private val _failures = Channel<Unit>(Channel.BUFFERED)
    val failures: Flow<Unit> = _failures.receiveAsFlow()

    /** True from a tap on power until the TV reports its new state, which takes it up to 7 seconds. */
    private val _switchingPower = MutableStateFlow(false)
    val switchingPower: StateFlow<Boolean> = _switchingPower.asStateFlow()

    private var presses = 0L
    private var pending = 0

    fun press(key: TvKey) {
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) { send(key) }
    }

    private suspend fun send(key: TvKey): TvResult<Unit> {
        val id = ++presses
        pending++
        var result: TvResult<Unit> = TvResult.Failure(TvError.Timeout)
        try {
            result = keys.press(key)
        } finally {
            // Also when the power deadline cancels a key that is still waiting its turn.
            pending--
            val sent = result is TvResult.Success
            _feedback.value = KeyFeedback(key, sent, id)
            if (!sent) _failures.trySend(Unit)
            if (sent && key in changesLiveValues) refreshLive()
        }
        return result
    }

    /**
     * Off, or on from standby. Both are the same toggle key, so taps are ignored until the TV reports the change,
     * or for [POWER_TIMEOUT] from the tap: a second one would undo the first.
     */
    fun togglePower() {
        val wasOn = when (connection.value) {
            is ConnectionState.Connected -> true
            is ConnectionState.Standby -> false
            else -> return
        }
        if (!_switchingPower.compareAndSet(expect = false, update = true)) return
        viewModelScope.launch {
            try {
                withTimeoutOrNull(POWER_TIMEOUT) {
                    if (!send(TvKey.Standby).isRefusal()) {
                        connection.first {
                            if (wasOn) it is ConnectionState.Standby else it is ConnectionState.Connected
                        }
                    }
                }
            } finally {
                _switchingPower.value = false
            }
        }
    }

    /**
     * A repeat from a key kept down. Android sends them faster than the TV answers, so one is skipped while a press
     * is still on its way: otherwise they would queue up and the volume would keep moving after the key is released.
     */
    fun repeat(key: TvKey) {
        if (pending == 0) press(key)
    }

    fun open(app: AppShortcut) {
        val id = ++presses
        viewModelScope.launch {
            val feedback = AppFeedback(app, apps.launch(app), id)
            _feedback.value = feedback
            if (!feedback.sent) _failures.send(Unit)
        }
    }

    /** The TV certainly didn't act. After a timeout or a lost connection, it may have got the key all the same. */
    private fun TvResult<Unit>.isRefusal(): Boolean = this is TvResult.Failure &&
        (error is TvError.Http || error == TvError.Unauthorized || error == TvError.CertificateMismatch)

    internal companion object {
        val POWER_TIMEOUT = 10.seconds
        private const val STOP_TIMEOUT_MILLIS = 5_000L
        private val changesLiveValues =
            setOf(TvKey.VolumeUp, TvKey.VolumeDown, TvKey.Mute, TvKey.ChannelUp, TvKey.ChannelDown)
    }
}
