package com.lucaquaglio.telecomando.core.data

import com.lucaquaglio.telecomando.core.data.pairing.DefaultPairingRepository
import com.lucaquaglio.telecomando.core.data.pairing.PairingClientFactory
import com.lucaquaglio.telecomando.core.data.store.PairingStore
import com.lucaquaglio.telecomando.core.model.PairedTv
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvEndpoint
import com.lucaquaglio.telecomando.core.network.TvError
import com.lucaquaglio.telecomando.core.network.TvResult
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
import org.junit.Test

class PairingRepositoryTest {
    private val store = FakeStore()
    private var grantAnswer = """{"error_id":"SUCCESS"}"""
    private val pins = mutableListOf<String>()

    private val clients = PairingClientFactory { host, credentials, onCertificateSeen ->
        JointSpaceClient(
            endpoint = TvEndpoint(host),
            engine = MockEngine { request ->
                onCertificateSeen("cd".repeat(32))
                val body = String(request.body.toByteArray())
                val answer = if (request.url.encodedPath.endsWith("pair/request")) {
                    """{"error_id":"SUCCESS","auth_key":"k3y","timestamp":42,"timeout":60}"""
                } else {
                    pins += Regex(""""pin":"(\d+)"""").find(body)!!.groupValues[1]
                    grantAnswer
                }
                respond(answer, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
            },
            credentials = credentials,
        )
    }

    private val repository = DefaultPairingRepository(store, clients)

    @Test
    fun `a right PIN saves the TV with its certificate and credentials`() = runTest {
        assertEquals(TvResult.Success(Unit), repository.start("192.168.1.20", "Philips 65OLED803"))
        val result = repository.confirm("1234")
        val expected = PairedTv("192.168.1.20", "Philips 65OLED803", "dev0123456789abc", "k3y", "cd".repeat(32))
        assertEquals(TvResult.Success(expected), result)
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
    fun `confirm without start is refused`() = runTest {
        assertEquals(TvResult.Failure(TvError.PairingRefused("NOT_STARTED")), repository.confirm("1234"))
    }

    private class FakeStore : PairingStore {
        val current = MutableStateFlow<PairedTv?>(null)
        override val currentTv = current

        override suspend fun deviceId() = "dev0123456789abc"

        override suspend fun save(tv: PairedTv) {
            current.value = tv
        }
    }
}
