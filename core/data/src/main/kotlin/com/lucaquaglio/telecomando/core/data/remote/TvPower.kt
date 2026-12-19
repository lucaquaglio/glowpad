package com.lucaquaglio.telecomando.core.data.remote

import com.lucaquaglio.telecomando.core.data.connection.ConnectionScope
import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import com.lucaquaglio.telecomando.core.network.TvError
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.input.TvKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Turns the TV off, or on from standby. Both are the same toggle key, so a second one sent before the TV has switched
 * would undo the first: there is one of these for the whole app, and it ignores taps until the TV is done.
 */
@Singleton
class TvPower(val connection: StateFlow<ConnectionState>, private val scope: CoroutineScope) {
    @Inject
    constructor(connection: TvConnection, @ConnectionScope scope: CoroutineScope) : this(connection.state, scope)

    /** True from a tap until the TV reports its new state, which takes it up to 7 seconds. */
    val switching: StateFlow<Boolean> get() = _switching.asStateFlow()
    private val _switching = MutableStateFlow(false)

    /**
     * Sends [TvKey.Standby] with [press] and waits for that TV to report the change [from] how it was, for [TIMEOUT]
     * from the tap at most. Does nothing while the TV can't be reached or is still switching. If the caller goes away,
     * taps are ignored all the same until then, because the key may have been sent.
     */
    suspend fun toggle(from: ConnectionState = connection.value, press: suspend (TvKey) -> TvResult<Unit>) {
        val wasOn = from is ConnectionState.Connected
        if (!wasOn && from !is ConnectionState.Standby) return
        if (!_switching.compareAndSet(expect = false, update = true)) return
        val switched = scope.launch {
            withTimeoutOrNull(TIMEOUT) {
                connection.first {
                    val done = if (wasOn) it is ConnectionState.Standby else it is ConnectionState.Connected
                    done && it.tv?.id == from.tv?.id
                }
            }
        }
        switched.invokeOnCompletion { _switching.value = false }
        val result = withTimeoutOrNull(TIMEOUT) { press(TvKey.Standby) }
        if (result?.isRefusal() == true) switched.cancel()
        switched.join()
    }

    /** The TV certainly didn't act. After a timeout or a lost connection, it may have got the key all the same. */
    private fun TvResult<Unit>.isRefusal(): Boolean = this is TvResult.Failure &&
        (error is TvError.Http || error == TvError.Unauthorized || error == TvError.CertificateMismatch)

    companion object {
        val TIMEOUT = 10.seconds
    }
}
