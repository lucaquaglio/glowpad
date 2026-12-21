package com.lucaquaglio.glowpad.core.data.connection

import com.lucaquaglio.glowpad.core.data.store.PairingStore
import com.lucaquaglio.glowpad.core.model.PairedTv
import com.lucaquaglio.glowpad.core.network.JointSpaceClient
import com.lucaquaglio.glowpad.core.network.JointSpaceClientFactory
import com.lucaquaglio.glowpad.core.network.TvCredentials
import com.lucaquaglio.glowpad.core.network.TvEndpoint
import com.lucaquaglio.glowpad.core.network.TvError
import com.lucaquaglio.glowpad.core.network.TvResult
import com.lucaquaglio.glowpad.core.network.getOrNull
import com.lucaquaglio.glowpad.core.network.power.PowerState
import com.lucaquaglio.glowpad.core.network.power.powerState
import com.lucaquaglio.glowpad.core.network.wake.macAddresses
import java.io.IOException
import java.security.GeneralSecurityException
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** How the app sees the current TV right now. */
sealed interface ConnectionState {
    val tv: PairedTv?

    /** No TV paired yet. */
    data object NoTv : ConnectionState {
        override val tv = null
    }

    /** A paired TV whose state isn't known yet (first check under way). */
    data class Connecting(override val tv: PairedTv) : ConnectionState

    data class Connected(override val tv: PairedTv) : ConnectionState

    /** Screen off but reachable: it can be woken with the power key. */
    data class Standby(override val tv: PairedTv) : ConnectionState

    /** Nothing answers: deep standby, off the Wi-Fi, or a new IP address. Retried with backoff. */
    data class Offline(override val tv: PairedTv) : ConnectionState

    /** The TV no longer accepts our credentials (pairing removed on the TV): pair again. */
    data class Unauthorized(override val tv: PairedTv) : ConnectionState

    /** The TV shows a different certificate from the one seen at pairing: pair again to trust it. */
    data class CertificateChanged(override val tv: PairedTv) : ConnectionState
}

/** The same state for [latest], the TV as the store has it now: a new name or newly learnt addresses. */
private fun ConnectionState.about(latest: PairedTv): ConnectionState = when (this) {
    ConnectionState.NoTv -> this
    is ConnectionState.Connecting -> copy(tv = latest)
    is ConnectionState.Connected -> copy(tv = latest)
    is ConnectionState.Standby -> copy(tv = latest)
    is ConnectionState.Offline -> copy(tv = latest)
    is ConnectionState.Unauthorized -> copy(tv = latest)
    is ConnectionState.CertificateChanged -> copy(tv = latest)
}

/** What a TV said to a poll that started after [asked] calls of [TvConnection.check]. */
private data class Answer(val state: ConnectionState, val asked: Int) {
    fun isShownBy(shown: ConnectionState) = shown::class == state::class && shown.tv?.id == state.tv?.id
}

/** Like [PairingStore.rememberMacAddresses], but false instead of an exception if the phone can't save them. */
private suspend fun PairingStore.rememberQuietly(id: String, macs: List<String>): Boolean = try {
    rememberMacAddresses(id, macs)
    true
} catch (_: IOException) {
    false
} catch (_: GeneralSecurityException) {
    false
}

/**
 * Asks a TV for its hardware addresses until they are saved: right away, then again after [RETRY_ANSWERS] answers,
 * twice that, and so on, at most [MAX_ATTEMPTS] times for one connection, so a TV that never says doesn't cost a
 * request on every heartbeat.
 */
private class MacLearning(@Volatile private var learnt: Boolean) {
    private var attempts = 0
    private var answersSince = 0
    private var running: Job? = null

    /** Called for each answer from the TV; [learn] returns true once the addresses are saved. */
    fun onAnswer(scope: CoroutineScope, learn: suspend () -> Boolean) {
        answersSince++
        val due = answersSince > RETRY_ANSWERS * attempts && attempts < MAX_ATTEMPTS
        if (learnt || running?.isActive == true || !due) return
        attempts++
        answersSince = 0
        running = scope.launch { if (learn()) learnt = true }
    }

    companion object {
        const val RETRY_ANSWERS = 30
        const val MAX_ATTEMPTS = 4
    }
}

/** What a connection depends on: everything but the name and the hardware addresses. */
private fun PairedTv.link(): PairedTv = copy(name = "", macAddresses = emptyList())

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
 * polls in a row without the right TV it also looks for it at another address, which takes effect through the store.
 * A new name changes [state] but keeps the link. The first time a TV answers without known hardware addresses, it
 * asks for them and stores them, for waking the TV from deep standby later.
 */
@Singleton
class TvConnection internal constructor(
    private val store: PairingStore,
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

    private val retries = Channel<Unit>(Channel.CONFLATED)
    private val asks = AtomicInteger()
    private val answers = MutableStateFlow<Answer?>(null)

    @Volatile private var current: Pair<PairedTv, JointSpaceClient>? = null

    val state: StateFlow<ConnectionState> = store.currentTv
        .distinctUntilChanged { old, new -> old?.link() == new?.link() }
        .flatMapLatest { tv ->
            if (tv == null) {
                current?.let { (forgotten, _) -> discard(forgotten) }
                flowOf(ConnectionState.NoTv)
            } else {
                val latest = store.currentTv.filter { it?.link() == tv.link() }.map { it ?: tv }
                watch(tv).combine(latest) { state, current -> state.about(current) }
            }
        }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ConnectionState.NoTv)

    /** The client for the current TV, or null when none is paired. Commands go through this. */
    fun client(): JointSpaceClient? = current?.second

    /** The client for [tv], or null once it's no longer the current TV. */
    fun client(tv: PairedTv): JointSpaceClient? = current?.takeIf { it.first.id == tv.id }?.second

    /** The TV in use as the phone has it stored, also when nothing observes [state]. */
    suspend fun selected(): PairedTv? = store.currentTv.first()

    /**
     * For a tap made outside the app: asks [tv] how it is now, because [state] may be from the last time the app was
     * used. Returns [ConnectionState.Connected] or [ConnectionState.Standby], which [state] then shows too, or null if
     * the TV doesn't answer within [ANSWER_TIMEOUT] or is no longer the current one.
     */
    suspend fun check(tv: PairedTv): ConnectionState? {
        val asked = asks.incrementAndGet()
        retry()
        return withTimeoutOrNull(ANSWER_TIMEOUT) {
            combine(state, answers) { shown, answer ->
                shown.takeIf { answer != null && answer.asked >= asked && answer.isShownBy(it) }
            }.first { (it is ConnectionState.Connected || it is ConnectionState.Standby) && it.tv?.id == tv.id }
        }
    }

    /** Checks an offline TV again now instead of after the backoff, because the phone may be able to reach it again. */
    fun retry() {
        retries.trySend(Unit)
    }

    private fun watch(tv: PairedTv): Flow<ConnectionState> = channelFlow {
        send(ConnectionState.Connecting(tv))
        var failures = 0
        var misses = 0
        var search: Job? = null
        val macs = MacLearning(learnt = tv.macAddresses.isNotEmpty())
        while (true) {
            val asked = asks.get()
            val next = poll(tv)
            send(next)
            answers.value = Answer(next, asked)
            if (next is ConnectionState.Connected || next is ConnectionState.Standby) {
                macs.onAnswer(this) {
                    val found = clientFor(tv).macAddresses().getOrNull()
                    !found.isNullOrEmpty() && store.rememberQuietly(tv.id, found)
                }
            }
            failures = if (next is ConnectionState.Offline) failures + 1 else 0
            // Another TV at this address means that this one has moved.
            val missing = next is ConnectionState.Offline || next is ConnectionState.CertificateChanged
            misses = if (missing) misses + 1 else 0
            if (misses == 0) {
                search?.cancel()
                search = null
            } else if (misses >= FAILURES_BEFORE_SEARCH && search == null) {
                search = launch { searchFor(tv) }
            }
            if (withTimeoutOrNull(backoff(failures)) { retries.receive() } != null) failures = 0
        }
    }

    private suspend fun poll(tv: PairedTv): ConnectionState {
        return when (val result = clientFor(tv).powerState()) {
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
    }

    private suspend fun searchFor(tv: PairedTv) {
        while (true) {
            finder.find(tv)
            delay(SEARCH_INTERVAL)
        }
    }

    private fun discard(tv: PairedTv) {
        val existing = current ?: return
        if (existing.first.link() != tv.link()) return
        current = null
        existing.second.close()
    }

    private fun clientFor(tv: PairedTv): JointSpaceClient {
        val existing = current
        if (existing != null && existing.first.link() == tv.link()) return existing.second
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
        val ANSWER_TIMEOUT = 5.seconds

        /** One lost heartbeat is usually the Wi-Fi, not a new address. */
        const val FAILURES_BEFORE_SEARCH = 2
        val SEARCH_INTERVAL = 30.seconds
        private const val MAX_SHIFT = 4
        private val STOP_TIMEOUT_MILLIS = 5_000.milliseconds.inWholeMilliseconds
    }
}
