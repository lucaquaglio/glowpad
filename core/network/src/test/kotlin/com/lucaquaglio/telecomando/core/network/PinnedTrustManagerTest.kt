package com.lucaquaglio.telecomando.core.network

import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.tls.HandshakeCertificates
import okhttp3.tls.HeldCertificate
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/** Real TLS against a local server with a self-signed certificate, like the TV's. */
class PinnedTrustManagerTest {
    private val tvCertificate = HeldCertificate.Builder().commonName("Philips TV").build()
    private val server = MockWebServer()

    @BeforeEach
    fun start() {
        server.useHttps(HandshakeCertificates.Builder().heldCertificate(tvCertificate).build().sslSocketFactory())
        server.start()
    }

    @AfterEach
    fun stop() = server.close()

    private fun client(pin: String?, seen: (String) -> Unit = {}) = JointSpaceClientFactory.create(
        endpoint = TvEndpoint(host = server.hostName, port = server.port),
        credentials = { null },
        pinnedCertificateSha256 = pin,
        onCertificateSeen = seen,
    )

    @Test
    fun `while pairing any certificate is accepted and its fingerprint reported`() = runTest {
        server.enqueue(MockResponse.Builder().addHeader("Content-Type", "application/json").body("{}").build())
        var seen: String? = null
        val result = client(pin = null) { seen = it }.system()
        assertTrue(result is TvResult.Success, result.toString())
        assertEquals(64, seen?.length)
    }

    @Test
    fun `the pinned certificate is accepted`() = runTest {
        server.enqueue(MockResponse.Builder().addHeader("Content-Type", "application/json").body("{}").build())
        var fingerprint = ""
        server.enqueue(MockResponse.Builder().addHeader("Content-Type", "application/json").body("{}").build())
        client(pin = null) { fingerprint = it }.system()
        assertTrue(client(pin = fingerprint).system() is TvResult.Success)
    }

    @Test
    fun `a different certificate is rejected`() = runTest {
        server.enqueue(MockResponse.Builder().addHeader("Content-Type", "application/json").body("{}").build())
        val result = client(pin = "0".repeat(64)).system()
        assertEquals(TvResult.Failure(TvError.CertificateMismatch), result)
    }
}
