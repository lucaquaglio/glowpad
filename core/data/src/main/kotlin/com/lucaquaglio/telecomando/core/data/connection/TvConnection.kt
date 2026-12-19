package com.lucaquaglio.telecomando.core.data.connection

import com.lucaquaglio.telecomando.core.data.store.PairingStore
import com.lucaquaglio.telecomando.core.model.PairedTv
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.JointSpaceClientFactory
import com.lucaquaglio.telecomando.core.network.TvCredentials
import com.lucaquaglio.telecomando.core.network.TvEndpoint
import com.lucaquaglio.telecomando.core.network.TvError
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.power.PowerState
import com.lucaquaglio.telecomando.core.network.power.powerState
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** How the app sees the current TV right now. */
sealed interface ConnectionState {
    /** No TV paired yet. */
    data object NoTv : ConnectionState

    /** A paired TV whose state isn't known yet (first check under way). */
    data class Connecting(val tv: PairedTv) : ConnectionState

    data class Connected(val tv: PairedTv) : ConnectionState

    /** Screen off but reachable: it can be woken with the power key. */
    data class Standby(val tv: PairedTv) : ConnectionState

    /** Nothing answers: deep standby, off the Wi-Fi, or a new IP address. Retried with backoff. */
    data class Offline(val tv: PairedTv) : ConnectionState

    /** The TV no longer accepts our credentials (pairing removed on the TV): pair again. */
    data class Unauthorized(val tv: PairedTv) : ConnectionState

    /** The TV shows a different certificate from the one seen at pairing: pair again to trust it. */
    data class CertificateChanged(val tv: PairedTv) : ConnectionState
}

/** Builds the pinned, authenticated client for a paired TV; replaced in tests. */
fun interface TvClientFactory {
    fun create(tv: PairedTv): JointSpaceClient
}

internal class DefaultTvClientFactory @Inject constructor() : TvClientFactory {
    override fun create(tv: PairedTv): JointSpaceClient = JointSpaceClientFactory.create(
        endpoint = TvEndpoint(tv.host),
        credentials = { TvCredentials(tv.deviceId, tv.authKey) },
        pinnedCertificateSha256 = tv.certificateSha256,
    )
}

/**
 * The live link to the current TV. While anyone observes [state], it checks `powerstate` every
 * [HEARTBEAT] (so a change shows within two seconds) and backs off up to [MAX_BACKOFF] while the TV is offline;
 * it stops when nobody is looking, such as when the app is in the background. After [FAILURES_BEFORE_SEARCH]
 * failures in a row it also looks for the TV at another address, which takes effect through the store.
 */
@Singleton
class TvConnection internal constructor(
    store: PairingStore,
    private val clients: TvClientFactory,
    private val finder: TvFinder,
    scope: CoroutineScope,
    private val heartbeat: Duration,
) {
    @Inject
    internal constructor(
        store: PairingStore,
        clients: TvClientFactory,
        finder: TvFinder,
        @ConnectionScope scope: CoroutineScope,
    ) : this(store, clients, finder, scope, HEARTBEAT)

    @Volatile private var current: Pair<PairedTv, JointSpaceClient>? = null

    val state: StateFlow<ConnectionState> = store.currentTv
        .distinctUntilChanged()
        .flatMapLatest { tv -> if (tv == null) flowOf(ConnectionState.NoTv) else watch(tv) }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ConnectionState.NoTv)

    /** The client for the current TV, or null when none is paired. Commands go through this. */
    fun client(): JointSpaceClient? = current?.second

    private fun watch(tv: PairedTv): Flow<ConnectionState> = channelFlow {
        send(ConnectionState.Connecting(tv))
        var failures = 0
        var search: Job? = null
        while (true) {
            val next = when (val result = clientFor(tv).powerState()) {
                is TvResult.Success -> when (result.value) {
                    PowerState.Standby -> ConnectionState.Standby(tv)
                    // It answered an authenticated request, so it's reachable and takes commands; a power value
                    // this app doesn't know yet is closer to on than to off.
                    PowerState.On, PowerState.Unknown -> ConnectionState.Connected(tv)
                }
                is TvResult.Failure -> when (result.error) {
                    TvError.Unauthorized -> ConnectionState.Unauthorized(tv)
                    TvError.CertificateMismatch -> {
                        // The client's trust manager remembers the refusal and would report every later failure
                        // as a mismatch too, so the next poll starts from a fresh client.
                        discard(tv)
                        ConnectionState.CertificateChanged(tv)
                    }
                    else -> ConnectionState.Offline(tv)
                }
            }
            send(next)
            failures = if (next is ConnectionState.Offline) failures + 1 else 0
            if (failures == 0) {
                search?.cancel()
                search = null
            } else if (failures >= FAILURES_BEFORE_SEARCH && search == null) {
                search = launch { searchFor(tv) }
            }
            delay(backoff(failures))
        }
    }

    private suspend fun searchFor(tv: PairedTv) {
        while (true) {
            finder.find(tv)
            delay(SEARCH_INTERVAL)
        }
    }

    private fun discard(tv: PairedTv) {
        val existing = current ?: return
        if (existing.first != tv) return
        current = null
        existing.second.close()
    }

    private fun clientFor(tv: PairedTv): JointSpaceClient {
        val existing = current
        if (existing != null && existing.first == tv) return existing.second
        existing?.second?.close()
        return clients.create(tv).also { current = tv to it }
    }

    /** Heartbeat while things are fine; 2, 4, 8 … heartbeats up to [MAX_BACKOFF] while the TV is offline. */
    private fun backoff(failures: Int): Duration {
        if (failures == 0) return heartbeat
        val factor = 1L shl (failures.coerceAtMost(MAX_SHIFT))
        return (heartbeat * factor.toInt()).coerceAtMost(MAX_BACKOFF)
    }

    companion object {
        val HEARTBEAT = 1.seconds
        val MAX_BACKOFF = 8.seconds

        /** One lost heartbeat is usually the Wi-Fi, not a new address. */
        const val FAILURES_BEFORE_SEARCH = 2
        val SEARCH_INTERVAL = 30.seconds
        private const val MAX_SHIFT = 4
        private val STOP_TIMEOUT_MILLIS = 5_000.milliseconds.inWholeMilliseconds
    }
}
