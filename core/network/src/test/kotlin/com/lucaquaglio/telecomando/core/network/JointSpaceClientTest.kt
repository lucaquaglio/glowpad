package com.lucaquaglio.telecomando.core.network

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.net.ConnectException
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class JointSpaceClientTest {
    private val endpoint = TvEndpoint("192.168.1.20")
    private val credentials = TvCredentials("deviceid12345678", "authkey")
    private val json = headersOf(HttpHeaders.ContentType, "application/json")

    private fun client(
        handler: suspend MockRequestHandleScope.(HttpRequestData) -> io.ktor.client.request.HttpResponseData,
    ) = JointSpaceClient(
        endpoint = endpoint,
        engine = MockEngine(handler),
        credentials = { credentials },
        timeouts = JointSpaceClient.Timeouts(connectMillis = 100, requestMillis = 200),
    )

    @Test
    fun `system is decoded from the TV's JSON`() = runTest {
        val tv = client { request ->
            assertEquals("https://192.168.1.20:1926/6/system", request.url.toString())
            respond(SYSTEM_JSON, HttpStatusCode.OK, json)
        }
        val result = tv.system()
        val system = (result as TvResult.Success).value
        assertEquals("65OLED803/12", system.name)
        assertEquals(6, system.apiVersion?.major)
        assertTrue(system.needsPairing)
    }

    @Test
    fun `key press is posted as JSON`() = runTest {
        var body = ""
        val tv = client { request ->
            body = String(request.body.toByteArray())
            respond("", HttpStatusCode.OK)
        }
        assertEquals(TvResult.Success(Unit), tv.sendKey("CursorUp"))
        assertEquals("""{"key":"CursorUp"}""", body)
    }

    @Test
    fun `digest challenge is answered and then reused without another 401`() = runTest {
        val authHeaders = mutableListOf<String?>()
        val tv = client { request ->
            val auth = request.headers[HttpHeaders.Authorization]
            authHeaders += auth
            if (auth == null) {
                respond("", HttpStatusCode.Unauthorized, headersOf(HttpHeaders.WWWAuthenticate, CHALLENGE))
            } else {
                respond("", HttpStatusCode.OK)
            }
        }
        assertEquals(TvResult.Success(Unit), tv.sendKey("VolumeUp"))
        assertEquals(TvResult.Success(Unit), tv.sendKey("VolumeDown"))

        // First key: unsigned attempt, then signed retry. Second key: signed straight away.
        assertEquals(3, authHeaders.size)
        assertEquals(null, authHeaders[0])
        assertTrue(authHeaders[1]!!.contains("nc=00000001"))
        assertTrue(authHeaders[2]!!.contains("nc=00000002"))
        assertTrue(authHeaders[2]!!.contains("""uri="/6/input/key""""))
    }

    @Test
    fun `wrong credentials map to Unauthorized`() = runTest {
        val tv = client {
            respond("", HttpStatusCode.Unauthorized, headersOf(HttpHeaders.WWWAuthenticate, CHALLENGE))
        }
        assertEquals(TvResult.Failure(TvError.Unauthorized), tv.sendKey("Home"))
    }

    @Test
    fun `refused connection maps to Offline`() = runTest {
        val tv = client { throw ConnectException("Connection refused") }
        assertEquals(TvResult.Failure(TvError.Offline), tv.system())
    }

    @Test
    fun `connect timeout maps to Offline`() = runTest {
        val tv = client { throw ConnectTimeoutException("connect timed out") }
        assertEquals(TvResult.Failure(TvError.Offline), tv.system())
    }

    @Test
    fun `slow answer maps to Timeout`() = runTest {
        val tv = client {
            delay(10_000)
            respond(SYSTEM_JSON, HttpStatusCode.OK, json)
        }
        assertEquals(TvResult.Failure(TvError.Timeout), tv.system())
    }

    @Test
    fun `server error maps to Http status`() = runTest {
        val tv = client { respondError(HttpStatusCode.InternalServerError) }
        assertEquals(TvResult.Failure(TvError.Http(500)), tv.sendKey("Back"))
    }

    @Test
    fun `garbage JSON maps to Protocol`() = runTest {
        val tv = client { respond("{not json", HttpStatusCode.OK, json) }
        assertTrue((tv.system() as TvResult.Failure).error is TvError.Protocol)
    }

    private companion object {
        const val CHALLENGE = """Digest realm="XTV", qop="auth,auth-int", nonce="abc123", opaque="xyz""""
        val SYSTEM_JSON = """
            {"menulanguage":"Italian","name":"65OLED803/12","country":"Italy",
             "api_version":{"Major":6,"Minor":2,"Patch":0},
             "featuring":{"systemfeatures":{"tvtype":"consumer","pairing_type":"digest_auth_pairing","os_type":"MSAF_2019_P"}}}
        """.trimIndent()
    }
}
