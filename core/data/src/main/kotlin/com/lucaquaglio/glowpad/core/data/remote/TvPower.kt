package com.lucaquaglio.glowpad.core.data.remote

import com.lucaquaglio.glowpad.core.data.connection.ConnectionScope
import com.lucaquaglio.glowpad.core.data.connection.ConnectionState
import com.lucaquaglio.glowpad.core.data.connection.TvConnection
import com.lucaquaglio.glowpad.core.model.PairedTv
import com.lucaquaglio.glowpad.core.network.TvError
import com.lucaquaglio.glowpad.core.network.TvResult
import com.lucaquaglio.glowpad.core.network.input.TvKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Why the last attempt to wake [tvId] from deep standby didn't work. */
data class WakeFailure(val tvId: String, val reason: Reason) {
    enum class Reason {
        /** The app hasn't learnt the TV's hardware address yet: it does the first time the TV answers. */
        UnknownAddress,

        /** Packets went out but the TV didn't answer: Wake-on-LAN is probably off on the TV. */
        NoAnswer,
    }
}

/**
 * Turns the TV off, or on from standby. Both are the same toggle key, so a second one sent before the TV has switched
 * would undo the first: there is one of these for the whole app, and it ignores taps until the TV is done.
 *
 * A TV in deep standby doesn't answer at all and shows as offline: then a tap sends Wake-on-LAN packets to its stored
 * hardware addresses until it answers, and presses power as well if it only wakes as far as standby.
 */
@Singleton
class TvPower(
    val connection: StateFlow<ConnectionState>,
    private val scope: CoroutineScope,
    private val waker: TvWaker = TvWaker { false },
    private val retry: () -> Unit = {},
) {
    @Inject
    constructor(connection: TvConnection, @ConnectionScope scope: CoroutineScope, waker: TvWaker) :
        this(connection.state, scope, waker, connection::retry)

    /** True from a tap until the TV reports its new state, which takes it up to 7 seconds (or [WAKE_TIMEOUT]). */
    val switching: StateFlow<Boolean> get() = _switching.asStateFlow()
    private val _switching = MutableStateFlow(false)

    /** True while [switching] is on its way to on, so a TV that drops off the network while turning off isn't. */
    val turningOn: StateFlow<Boolean> get() = _turningOn.asStateFlow()
    private val _turningOn = MutableStateFlow(false)

    /** Set when waking the TV from deep standby failed, cleared by the next tap. */
    val wakeFailure: StateFlow<WakeFailure?> get() = _wakeFailure.asStateFlow()
    private val _wakeFailure = MutableStateFlow<WakeFailure?>(null)

    /**
     * Sends [TvKey.Standby] with [press] and waits for that TV to report the change [from] how it was, for [TIMEOUT]
     * from the tap at most. Does nothing while the TV is still switching. If the caller goes away, taps are ignored
     * all the same until then, because the key may have been sent. An offline TV is woken instead.
     */
    suspend fun toggle(from: ConnectionState = connection.value, press: suspend (TvKey) -> TvResult<Unit>) {
        if (from is ConnectionState.Offline) wake(from.tv, press) else switch(from, press)
    }

    private suspend fun switch(from: ConnectionState, press: suspend (TvKey) -> TvResult<Unit>) {
        val wasOn = from is ConnectionState.Connected
        if (!wasOn && from !is ConnectionState.Standby) return
        if (!_switching.compareAndSet(expect = false, update = true)) return
        _wakeFailure.value = null
        _turningOn.value = !wasOn
        val switched = scope.launch {
            withTimeoutOrNull(TIMEOUT) {
                connection.first {
                    val done = if (wasOn) it is ConnectionState.Standby else it is ConnectionState.Connected
                    done && it.tv?.id == from.tv?.id
                }
            }
        }
        switched.invokeOnCompletion {
            _turningOn.value = false
            _switching.value = false
        }
        val result = withTimeoutOrNull(TIMEOUT) { press(TvKey.Standby) }
        if (result?.isRefusal() == true) switched.cancel()
        switched.join()
    }

    /**
     * Sends Wake-on-LAN packets every [WAKE_INTERVAL] and checks the TV again each time, for [WAKE_TIMEOUT] at most.
     * Nothing here is a toggle, so leaving the screen simply stops it, and so does choosing or forgetting a TV.
     */
    private suspend fun wake(tv: PairedTv, press: suspend (TvKey) -> TvResult<Unit>) {
        if (!_switching.compareAndSet(expect = false, update = true)) return
        _wakeFailure.value = null
        var woken: ConnectionState? = null
        try {
            _turningOn.value = true
            if (tv.macAddresses.isEmpty()) {
                _wakeFailure.value = WakeFailure(tv.id, WakeFailure.Reason.UnknownAddress)
                return
            }
            woken = withTimeoutOrNull(WAKE_TIMEOUT) {
                coroutineScope {
                    val sender = launch {
                        while (true) {
                            waker.wake(tv)
                            retry()
                            delay(WAKE_INTERVAL)
                        }
                    }
                    connection.first { it.tv?.id != tv.id || it.isAwake() }.also { sender.cancel() }
                }
            }
            if (woken == null) _wakeFailure.value = WakeFailure(tv.id, WakeFailure.Reason.NoAnswer)
        } finally {
            _turningOn.value = false
            _switching.value = false
        }
        // Up, but only as far as networked standby: the screen needs the power key as well. Asked again now, because
        // the TV may have gone on by itself meanwhile, and the key is a toggle that would turn it off again.
        val now = connection.value
        if (woken is ConnectionState.Standby && now is ConnectionState.Standby && now.tv.id == tv.id) switch(now, press)
    }

    private fun ConnectionState.isAwake() = this is ConnectionState.Connected || this is ConnectionState.Standby

    /** The TV certainly didn't act. After a timeout or a lost connection, it may have got the key all the same. */
    private fun TvResult<Unit>.isRefusal(): Boolean = this is TvResult.Failure &&
        (error is TvError.Http || error == TvError.Unauthorized || error == TvError.CertificateMismatch)

    companion object {
        val TIMEOUT = 10.seconds

        /** A Philips TV takes 10 to 15 seconds from the packet to answering on the network. */
        val WAKE_TIMEOUT = 30.seconds
        val WAKE_INTERVAL = 2.seconds
    }
}
