package com.lucaquaglio.telecomando.core.data.remote

import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import com.lucaquaglio.telecomando.core.network.TvError
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.input.TvKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Turns the TV off, or on from standby. Both are the same toggle key, so a second one sent before the TV has switched
 * would undo the first: there is one of these for the whole app, and it ignores taps until the TV is done.
 */
@Singleton
class TvPower(val connection: StateFlow<ConnectionState>) {
    @Inject
    constructor(connection: TvConnection) : this(connection.state)

    /** True from a tap until the TV reports its new state, which takes it up to 7 seconds. */
    val switching: StateFlow<Boolean> get() = _switching.asStateFlow()
    private val _switching = MutableStateFlow(false)

    /**
     * Sends [TvKey.Standby] with [press] and waits for the TV to report the change, for [TIMEOUT] from the tap at
     * most. Does nothing while the TV can't be reached or is still switching.
     */
    suspend fun toggle(press: suspend (TvKey) -> TvResult<Unit>) {
        val wasOn = when (connection.value) {
            is ConnectionState.Connected -> true
            is ConnectionState.Standby -> false
            else -> return
        }
        if (!_switching.compareAndSet(expect = false, update = true)) return
        try {
            withTimeoutOrNull(TIMEOUT) {
                if (!press(TvKey.Standby).isRefusal()) {
                    connection.first {
                        if (wasOn) it is ConnectionState.Standby else it is ConnectionState.Connected
                    }
                }
            }
        } finally {
            _switching.value = false
        }
    }

    /** For a tap made outside the app, where nothing may have been watching the TV: first finds out how it is. */
    suspend fun toggleOnceKnown(press: suspend (TvKey) -> TvResult<Unit>) {
        withTimeoutOrNull(FIRST_ANSWER) {
            connection.first { it is ConnectionState.Connected || it is ConnectionState.Standby }
        } ?: return
        toggle(press)
    }

    /** The TV certainly didn't act. After a timeout or a lost connection, it may have got the key all the same. */
    private fun TvResult<Unit>.isRefusal(): Boolean = this is TvResult.Failure &&
        (error is TvError.Http || error == TvError.Unauthorized || error == TvError.CertificateMismatch)

    companion object {
        val TIMEOUT = 10.seconds
        val FIRST_ANSWER = 5.seconds
    }
}
