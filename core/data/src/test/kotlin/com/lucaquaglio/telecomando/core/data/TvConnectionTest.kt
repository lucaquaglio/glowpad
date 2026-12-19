package com.lucaquaglio.telecomando.core.data

import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.connection.TvClientFactory
import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import com.lucaquaglio.telecomando.core.data.store.PairingStore
import com.lucaquaglio.telecomando.core.model.PairedTv
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvEndpoint
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.net.ConnectException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class TvConnectionTest {
    private val tv = PairedTv("192.168.1.20", "Philips 65OLED803", "dev", "key", "ab".repeat(32))
    private val store = FakeStore()

    /** What the fake TV answers: "On", "Standby", 401, or null for nothing listening. */
    private var answer: Any? = "On"
    private var calls = 0

    /** The engine runs on the test scheduler, so virtual time covers the requests too. */
    private fun TestScope.clients() = TvClientFactory { paired ->
        JointSpaceClient(
            endpoint = TvEndpoint(paired.host),
            engine = MockEngine.create {
                dispatcher = StandardTestDispatcher(testScheduler)
                addHandler {
                    calls++
                    when (val a = answer) {
                        null -> throw ConnectException("refused")
                        is Int -> respond("", HttpStatusCode.fromValue(a))
                        else -> respond(
                            """{"powerstate":"$a"}""",
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    }
                }
            },
            credentials = { null },
        )
    }

    private fun TestScope.connection(): TvConnection {
        val connection = TvConnection(store, clients(), backgroundScope, heartbeat = 1.seconds)
        backgroundScope.launch { connection.state.collect {} }
        return connection
    }

    @Test
    fun `no TV paired`() = runTest {
        val connection = connection()
        runCurrent()
        assertEquals(ConnectionState.NoTv, connection.state.value)
    }

    @Test
    fun `a TV that answers On is connected`() = runTest {
        store.tv.value = tv
        val connection = connection()
        runCurrent()
        assertEquals(ConnectionState.Connected(tv), connection.state.value)
    }

    @Test
    fun `standby shows within two seconds`() = runTest {
        store.tv.value = tv
        val connection = connection()
        runCurrent()
        answer = "Standby"
        advanceTimeBy(1_100)
        assertEquals(ConnectionState.Standby(tv), connection.state.value)
    }

    @Test
    fun `an offline TV is retried with backoff and reconnects`() = runTest {
        store.tv.value = tv
        answer = null
        val connection = connection()
        runCurrent()
        assertEquals(ConnectionState.Offline(tv), connection.state.value)
        calls = 0
        advanceTimeBy(15_000)
        // Backoff 2 s, 4 s, 8 s, 8 s … instead of one call per second.
        assertEquals(3, calls)
        answer = "On"
        advanceTimeBy(8_100)
        assertEquals(ConnectionState.Connected(tv), connection.state.value)
    }

    @Test
    fun `revoked pairing is reported`() = runTest {
        store.tv.value = tv
        answer = 401
        val connection = connection()
        runCurrent()
        assertEquals(ConnectionState.Unauthorized(tv), connection.state.value)
    }

    private class FakeStore : PairingStore {
        val tv = MutableStateFlow<PairedTv?>(null)
        override val currentTv = tv

        override suspend fun deviceId() = "dev"

        override suspend fun save(tv: PairedTv) {
            this.tv.value = tv
        }
    }
}
