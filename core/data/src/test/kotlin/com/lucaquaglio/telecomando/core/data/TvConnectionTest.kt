package com.lucaquaglio.telecomando.core.data

import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.connection.TvClientFactory
import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import com.lucaquaglio.telecomando.core.data.store.PairingStore
import com.lucaquaglio.telecomando.core.model.PairedTv
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvEndpoint
import com.lucaquaglio.telecomando.core.network.tls.CertificateMismatchException
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.net.ConnectException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class TvConnectionTest {
    private val tv = PairedTv("192.168.1.20", "Philips 65OLED803", "dev", "key", "ab".repeat(32))
    private val store = FakeStore()

    /** What the fake TV answers: "On", "Standby", 401, or null for nothing listening. */
    private var answer: Any? = "On"
    private var calls = 0
    private var created = 0
    private var searches = 0

    /** The engine runs on the test scheduler, so virtual time covers the requests too. */
    private fun TestScope.clients() = TvClientFactory { paired ->
        created++
        JointSpaceClient(
            endpoint = TvEndpoint(paired.host),
            engine = MockEngine.create {
                dispatcher = StandardTestDispatcher(testScheduler)
                addHandler {
                    calls++
                    when (val a = answer) {
                        null -> throw ConnectException("refused")
                        "mismatch" -> throw CertificateMismatchException("ab".repeat(32), "cd".repeat(32))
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
        val connection = TvConnection(store, clients(), { searches++ }, backgroundScope, heartbeat = 1.seconds)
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
    fun `an offline TV is checked at once when asked`() = runTest {
        store.tv.value = tv
        answer = null
        val connection = connection()
        advanceTimeBy(15_000)
        answer = "On"
        connection.retry()
        runCurrent()
        assertEquals(ConnectionState.Connected(tv), connection.state.value)
    }

    @Test
    fun `a check doesn't trust what the TV said before`() = runTest {
        store.tv.value = tv
        val connection = connection()
        runCurrent()
        answer = "Standby"
        assertEquals(ConnectionState.Standby(tv), connection.check(tv))
        assertEquals(ConnectionState.Standby(tv), connection.state.value)
        assertEquals(0, currentTime)
    }

    @Test
    fun `a check waits for the TV for five seconds`() = runTest {
        store.tv.value = tv
        answer = null
        val connection = connection()
        runCurrent()
        val first = async { connection.check(tv) }
        advanceTimeBy(1_900)
        answer = "On"
        assertEquals(ConnectionState.Connected(tv), first.await())
        answer = null
        advanceTimeBy(1_100)
        assertNull(connection.check(tv))
    }

    @Test
    fun `a tap for a TV no longer in use reaches none`() = runTest {
        store.tv.value = tv
        val connection = connection()
        runCurrent()
        val check = async { connection.check(tv) }
        store.tv.value = tv.copy(deviceId = "other")
        assertNull(check.await())
        assertNull(connection.client(tv))
        store.tv.value = null
        runCurrent()
        assertNull(connection.client())
    }

    @Test
    fun `a TV that stays offline is looked for every half minute, until it answers`() = runTest {
        store.tv.value = tv
        answer = null
        connection()
        runCurrent()
        assertEquals(0, searches)
        advanceTimeBy(2_100)
        assertEquals(1, searches)
        advanceTimeBy(30_000)
        assertEquals(2, searches)
        answer = "On"
        advanceTimeBy(60_000)
        assertEquals(2, searches)
    }

    @Test
    fun `a TV is looked for when another one has its address`() = runTest {
        store.tv.value = tv
        answer = "mismatch"
        val connection = connection()
        runCurrent()
        assertEquals(0, searches)
        advanceTimeBy(1_100)
        assertEquals(1, searches)
        assertEquals(ConnectionState.CertificateChanged(tv), connection.state.value)
    }

    @Test
    fun `a new name shows at once and keeps the connection`() = runTest {
        store.tv.value = tv
        val connection = connection()
        runCurrent()
        val client = connection.client()
        val renamed = tv.copy(name = "Salotto")
        store.tv.value = renamed
        runCurrent()
        assertEquals(ConnectionState.Connected(renamed), connection.state.value)
        advanceTimeBy(1_100)
        assertEquals(ConnectionState.Connected(renamed), connection.state.value)
        assertSame(client, connection.client())
    }

    @Test
    fun `a TV found at a new address is connected there`() = runTest {
        store.tv.value = tv
        val connection = connection()
        runCurrent()
        val moved = tv.copy(host = "192.168.1.50")
        store.tv.value = moved
        runCurrent()
        assertEquals(ConnectionState.Connected(moved), connection.state.value)
        assertEquals("192.168.1.50", connection.client()?.endpoint?.host)
    }

    @Test
    fun `revoked pairing is reported`() = runTest {
        store.tv.value = tv
        answer = 401
        val connection = connection()
        runCurrent()
        assertEquals(ConnectionState.Unauthorized(tv), connection.state.value)
    }

    @Test
    fun `after a certificate change the next poll uses a fresh client`() = runTest {
        store.tv.value = tv
        answer = "mismatch"
        val connection = connection()
        runCurrent()
        assertEquals(ConnectionState.CertificateChanged(tv), connection.state.value)
        // A real client's trust manager would keep reporting the mismatch, hiding that the TV went offline.
        answer = null
        advanceTimeBy(1_100)
        assertEquals(ConnectionState.Offline(tv), connection.state.value)
        assertEquals(2, created)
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
