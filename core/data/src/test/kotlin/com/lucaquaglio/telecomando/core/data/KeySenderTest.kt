package com.lucaquaglio.telecomando.core.data

import com.lucaquaglio.telecomando.core.data.remote.ConnectionKeySender
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvEndpoint
import com.lucaquaglio.telecomando.core.network.TvError
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.input.TvKey
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class KeySenderTest {
    private val received = mutableListOf<String>()

    private fun client(status: HttpStatusCode = HttpStatusCode.OK) = JointSpaceClient(
        endpoint = TvEndpoint("192.168.1.20"),
        engine = MockEngine { request ->
            val body = request.body.toByteArray().decodeToString()
            // The first key is the slowest, so a sender that didn't keep order would let the others overtake it.
            if (received.isEmpty()) delay(100)
            received += body
            respond("", status)
        },
        credentials = { null },
    )

    @Test
    fun `sends the JointSPACE key name`() = runTest {
        val sender = ConnectionKeySender { client() }
        assertEquals(TvResult.Success(Unit), sender.press(TvKey.Ok))
        assertEquals(listOf("""{"key":"Confirm"}"""), received)
    }

    @Test
    fun `quick presses reach the TV in order`() = runTest {
        val shared = client()
        val sender = ConnectionKeySender { shared }
        listOf(TvKey.Down, TvKey.Down, TvKey.Right, TvKey.Ok).map { async { sender.press(it) } }.awaitAll()
        assertEquals(
            listOf("CursorDown", "CursorDown", "CursorRight", "Confirm").map { """{"key":"$it"}""" },
            received,
        )
    }

    @Test
    fun `no TV means offline`() = runTest {
        val sender = ConnectionKeySender { null }
        assertEquals(TvResult.Failure(TvError.Offline), sender.press(TvKey.Home))
    }

    @Test
    fun `a refused key is reported`() = runTest {
        val sender = ConnectionKeySender { client(HttpStatusCode.Unauthorized) }
        assertEquals(TvResult.Failure(TvError.Unauthorized), sender.press(TvKey.Back))
    }
}
