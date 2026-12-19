package com.lucaquaglio.telecomando.core.network

import com.lucaquaglio.telecomando.core.network.pairing.PairingChallenge
import com.lucaquaglio.telecomando.core.network.pairing.PairingDevice
import com.lucaquaglio.telecomando.core.network.pairing.PairingSignature
import com.lucaquaglio.telecomando.core.network.pairing.grantPairing
import com.lucaquaglio.telecomando.core.network.pairing.requestPairing
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PairingTest {
    private val json = headersOf(HttpHeaders.ContentType, "application/json")
    private val device = PairingDevice(id = "abcdef0123456789", deviceName = "Pixel 10")
    private val challenge = PairingChallenge(authKey = "secret", timestamp = 1_700_000_000, timeoutSeconds = 60)

    private fun client(answer: String, seen: (String, String) -> Unit = { _, _ -> }) = JointSpaceClient(
        endpoint = TvEndpoint("192.168.1.20"),
        engine = MockEngine { request ->
            seen(request.url.encodedPath, String(request.body.toByteArray()))
            respond(answer, HttpStatusCode.OK, json)
        },
        credentials = { null },
    )

    @Test
    fun `signature matches the one Philips TVs expect`() {
        // Computed independently with Python's hmac module.
        assertEquals(
            "NTA5NGQwYjgxY2NiYjdmNjA5OWJjMGY5Mzg5ZDg4MmU5ZTJjZWJhNg==",
            PairingSignature.sign(1_700_000_000, "1234"),
        )
    }

    @Test
    fun `request returns the challenge and sends the device`() = runTest {
        var path = ""
        var body = ""
        val tv = client("""{"error_id":"SUCCESS","auth_key":"k3y","timestamp":42,"timeout":30}""") { p, b ->
            path = p
            body = b
        }
        assertEquals(TvResult.Success(PairingChallenge("k3y", 42, 30)), tv.requestPairing(device))
        assertEquals("/6/pair/request", path)
        val sent = Json.parseToJsonElement(body).jsonObject
        assertEquals("abcdef0123456789", sent["device"]!!.jsonObject["id"]!!.jsonPrimitive.content)
    }

    @Test
    fun `grant signs the PIN with the challenge timestamp`() = runTest {
        var body = ""
        val tv = client("""{"error_id":"SUCCESS"}""") { _, b -> body = b }
        assertEquals(TvResult.Success(Unit), tv.grantPairing(device, challenge, "1234"))
        val auth = Json.parseToJsonElement(body).jsonObject["auth"]!!.jsonObject
        assertEquals("1234", auth["pin"]!!.jsonPrimitive.content)
        assertEquals("1700000000", auth["auth_timestamp"]!!.jsonPrimitive.content)
        assertEquals(PairingSignature.sign(1_700_000_000, "1234"), auth["auth_signature"]!!.jsonPrimitive.content)
    }

    @Test
    fun `a wrong PIN is reported as such`() = runTest {
        val tv = client("""{"error_id":"INVALID_PIN","error_text":"Pairing failed"}""")
        assertEquals(TvResult.Failure(TvError.WrongPin), tv.grantPairing(device, challenge, "0000"))
    }

    @Test
    fun `other refusals keep the TV's code`() = runTest {
        val tv = client("""{"error_id":"TIMEOUT"}""")
        assertEquals(TvResult.Failure(TvError.PairingRefused("TIMEOUT")), tv.grantPairing(device, challenge, "1234"))
    }
}
