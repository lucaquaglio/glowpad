package com.lucaquaglio.glowpad.feature.remote

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lucaquaglio.glowpad.core.data.connection.ConnectionState
import com.lucaquaglio.glowpad.core.data.remote.AppLaunch
import com.lucaquaglio.glowpad.core.data.remote.AppLauncher
import com.lucaquaglio.glowpad.core.data.remote.AppShortcut
import com.lucaquaglio.glowpad.core.data.remote.KeySender
import com.lucaquaglio.glowpad.core.data.remote.LiveValues
import com.lucaquaglio.glowpad.core.data.remote.NowPlaying
import com.lucaquaglio.glowpad.core.data.remote.TvLiveValues
import com.lucaquaglio.glowpad.core.data.remote.TvNowPlaying
import com.lucaquaglio.glowpad.core.data.remote.TvPower
import com.lucaquaglio.glowpad.core.data.remote.WakeFailure
import com.lucaquaglio.glowpad.core.network.TvError
import com.lucaquaglio.glowpad.core.network.TvResult
import com.lucaquaglio.glowpad.core.network.input.TvKey
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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
    private val power: TvPower,
    val live: StateFlow<LiveValues>,
    nowPlaying: Flow<NowPlaying?>,
    private val refreshLive: () -> Unit,
    private val apps: AppLauncher,
    private val keys: KeySender,
) : ViewModel() {
    @Inject
    constructor(
        power: TvPower,
        live: TvLiveValues,
        nowPlaying: TvNowPlaying,
        apps: AppLauncher,
        keys: KeySender,
    ) : this(power, live.values, nowPlaying.state, live::refresh, apps, keys)

    /** Observed with the screen's lifecycle, so the heartbeat stops when the app leaves the screen. */
    val connection: StateFlow<ConnectionState> = power.connection

    /** What's on the TV's screen, null when it can't be told. */
    val nowPlaying: StateFlow<NowPlaying?> =
        nowPlaying.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    private val _feedback = MutableStateFlow<RemoteFeedback?>(null)
    val feedback: StateFlow<RemoteFeedback?> = _feedback.asStateFlow()

    /** One event per failed tap, consumed once: a rotation doesn't buzz again and quick failures aren't merged. */
    private val _failures = Channel<Unit>(Channel.BUFFERED)
    val failures: Flow<Unit> = _failures.receiveAsFlow()

    /** True from a tap on power until the TV reports its new state, which takes it up to 7 seconds. */
    val switchingPower: StateFlow<Boolean> = power.switching

    /** True while that new state is on. */
    val turningOn: StateFlow<Boolean> = power.turningOn

    /** Why the last tap on power couldn't wake the TV from deep standby, while it still doesn't answer. */
    val wakeFailure: StateFlow<WakeFailure.Reason?> = combine(power.wakeFailure, connection) { failure, state ->
        failure?.takeIf { state is ConnectionState.Offline && state.tv.id == it.tvId }?.reason
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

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

    /** Off, or on from standby or deep standby; ignored while the TV is still switching. */
    fun togglePower() {
        viewModelScope.launch { power.toggle(press = ::send) }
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

    internal companion object {
        private const val STOP_TIMEOUT_MILLIS = 5_000L
        private val changesLiveValues =
            setOf(TvKey.VolumeUp, TvKey.VolumeDown, TvKey.Mute, TvKey.ChannelUp, TvKey.ChannelDown)
    }
}
