package com.lucaquaglio.glowpad.core.data

import com.lucaquaglio.glowpad.core.data.pairing.DefaultPairingRepository
import com.lucaquaglio.glowpad.core.data.pairing.PairingClientFactory
import com.lucaquaglio.glowpad.core.data.store.PairingStore
import com.lucaquaglio.glowpad.core.model.PairedTv
import com.lucaquaglio.glowpad.core.network.JointSpaceClient
import com.lucaquaglio.glowpad.core.network.TvEndpoint
import com.lucaquaglio.glowpad.core.network.TvError
import com.lucaquaglio.glowpad.core.network.TvResult
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingRepositoryTest {
    private val store = FakeStore()
    private var grantAnswer = """{"error_id":"SUCCESS"}"""
    private val pins = mutableListOf<String>()
    private val deviceIds = mutableListOf<String>()
    private var refuseKey = false

    private val clients = PairingClientFactory { host, credentials, onCertificateSeen ->
        JointSpaceClient(
            endpoint = TvEndpoint(host),
            engine = MockEngine { request ->
                onCertificateSeen("cd".repeat(32))
                val body = String(request.body.toByteArray())
                val path = request.url.encodedPath
                val answer = when {
                    path.endsWith("pair/request") -> {
                        deviceIds += Regex(""""id":"(\w+)"""").find(body)!!.groupValues[1]
                        """{"error_id":"SUCCESS","auth_key":"k3y","timestamp":42,"timeout":60}"""
                    }
                    path.endsWith("pair/grant") -> {
                        pins += Regex(""""pin":"(\d+)"""").find(body)!!.groupValues[1]
                        grantAnswer
                    }
                    else -> """{"powerstate":"On"}"""
                }
                val status = if (refuseKey && path.endsWith("powerstate")) {
                    HttpStatusCode.Unauthorized
                } else {
                    HttpStatusCode.OK
                }
                respond(answer, status, headersOf(HttpHeaders.ContentType, "application/json"))
            },
            credentials = credentials,
        )
    }

    private val repository = DefaultPairingRepository(store, clients)

    @Test
    fun `a right PIN saves the TV with its certificate and credentials`() = runTest {
        assertEquals(TvResult.Success(1L), repository.start("192.168.1.20", "Philips 65OLED803"))
        val result = repository.confirm("1234") as TvResult.Success
        val expected = PairedTv(
            "192.168.1.20",
            "Philips 65OLED803",
            deviceIds.single(),
            "k3y",
            "cd".repeat(32),
            pairedAtMillis = result.value.pairedAtMillis,
        )
        assertEquals(expected, result.value)
        assertTrue(repository.isPairedSince("192.168.1.20", sinceMillis = 0))
        assertEquals(expected, store.current.value)
        assertEquals(listOf("1234"), pins)
    }

    @Test
    fun `a wrong PIN saves nothing`() = runTest {
        grantAnswer = """{"error_id":"INVALID_PIN"}"""
        repository.start("192.168.1.20", "Philips 65OLED803")
        assertEquals(TvResult.Failure(TvError.WrongPin), repository.confirm("0000"))
        assertNull(store.current.value)
    }

    @Test
    fun `every pairing uses a new device id`() = runTest {
        repeat(2) {
            repository.start("192.168.1.20", "Philips 65OLED803")
            assertTrue(repository.confirm("1234") is TvResult.Success)
        }
        assertEquals(2, deviceIds.toSet().size)
        assertTrue(deviceIds.all { it.length == 16 })
        assertEquals(deviceIds.last(), store.current.value?.deviceId)
    }

    @Test
    fun `a key the TV refuses right after the grant is not saved`() = runTest {
        refuseKey = true
        repository.start("192.168.1.20", "Philips 65OLED803")
        assertEquals(TvResult.Failure(TvError.Unauthorized), repository.confirm("1234"))
        assertNull(store.current.value)
    }

    @Test
    fun `a failed save is retried without asking the TV again`() = runTest {
        repository.start("192.168.1.20", "Philips 65OLED803")
        store.failSave = true
        assertEquals(TvResult.Failure(TvError.Storage), repository.confirm("1234"))
        store.failSave = false
        assertTrue(repository.confirm("1234") is TvResult.Success)
        assertEquals(listOf("1234"), pins)
    }

    @Test
    fun `cancelling an old attempt leaves the new one alone`() = runTest {
        val old = (repository.start("192.168.1.20", "Philips 65OLED803") as TvResult.Success).value
        repository.start("192.168.1.20", "Philips 65OLED803")
        repository.cancel(old)
        assertTrue(repository.confirm("1234") is TvResult.Success)
    }

    @Test
    fun `confirm without start is refused`() = runTest {
        assertEquals(TvResult.Failure(TvError.PairingRefused("NOT_STARTED")), repository.confirm("1234"))
    }

    private class FakeStore : PairingStore {
        val current = MutableStateFlow<PairedTv?>(null)
        var failSave = false
        override val currentTv = current

        override suspend fun save(tv: PairedTv) {
            if (failSave) throw java.io.IOException("disk full")
            current.value = tv
        }

        override suspend fun rememberMacAddresses(id: String, macs: List<String>) = Unit
    }
}
