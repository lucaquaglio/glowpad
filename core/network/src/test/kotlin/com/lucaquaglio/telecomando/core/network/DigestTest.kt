package com.lucaquaglio.telecomando.core.network

import com.lucaquaglio.telecomando.core.network.auth.Digest
import com.lucaquaglio.telecomando.core.network.auth.DigestChallenge
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class DigestTest {
    @Test
    fun `parses a Philips style challenge and prefers qop auth`() {
        val challenge = DigestChallenge.parse(
            """Digest realm="XTV", qop="auth,auth-int", nonce="n0nce", opaque="op"""",
        )!!
        assertEquals("XTV", challenge.realm)
        assertEquals("n0nce", challenge.nonce)
        assertEquals("auth", challenge.qop)
        assertEquals("op", challenge.opaque)
    }

    @Test
    fun `allows whitespace around the equals sign`() {
        val challenge = DigestChallenge.parse("""Digest realm = "XTV", nonce = "abc", qop = "auth"""")
        assertEquals("XTV", challenge?.realm)
        assertEquals("abc", challenge?.nonce)
        assertEquals("auth", challenge?.qop)
    }

    @Test
    fun `ignores non digest challenges`() {
        assertNull(DigestChallenge.parse("""Basic realm="x""""))
    }

    /** The worked example from RFC 2617 section 3.5. */
    @Test
    fun `matches the RFC 2617 example`() {
        val challenge = DigestChallenge(
            realm = "testrealm@host.com",
            nonce = "dcd98b7102dd2f0e8b11d0f600bfb0c093",
            qop = "auth",
            opaque = "5ccc069c403ebaf9f0171e9517f40e41",
            algorithm = null,
            stale = false,
        )
        val header = Digest.authorization(
            credentials = TvCredentials("Mufasa", "Circle Of Life"),
            challenge = challenge,
            method = "GET",
            uri = "/dir/index.html",
            nonceCount = 1,
            cnonce = "0a4f113b",
        )
        assertTrue(header.contains("""response="6629fae49393a05397450978507c4ef1""""), header)
        assertTrue(header.contains("nc=00000001"))
    }
}
