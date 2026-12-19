package com.lucaquaglio.telecomando.core.network.tls

import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.concurrent.atomic.AtomicReference
import javax.net.ssl.X509TrustManager

/**
 * Trust on first use for the TV's self-signed certificate.
 *
 * Philips TVs serve HTTPS with a self-signed certificate that no CA vouches for, so the usual chain check can't
 * work. Instead the app records the SHA-256 fingerprint of the certificate it sees while pairing (when the user is
 * looking at the TV's PIN) and from then on accepts only that certificate.
 *
 * @param pinnedSha256 the fingerprint stored at pairing, or null while pairing. Without one, the first certificate
 *   seen is pinned for the life of this trust manager, so a pairing session can't switch certificates halfway.
 * @param onCertificateSeen called with the fingerprint of each accepted certificate, so pairing can store it. Never
 *   called for a refused certificate.
 */
class PinnedTrustManager(pinnedSha256: String?, private val onCertificateSeen: (String) -> Unit = {}) :
    X509TrustManager {
    private val pin = AtomicReference(pinnedSha256?.lowercase())

    /** True once this trust manager has refused a certificate that doesn't match the pin. */
    @Volatile
    var rejectedCertificate: Boolean = false
        private set

    override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) {
        // No expiry check: TVs keep their self-signed certificate for years, and the pin is what we trust.
        val leaf = chain.firstOrNull() ?: throw CertificateException("The TV sent no certificate")
        val fingerprint = sha256(leaf)
        val expected = pin.updateAndGet { it ?: fingerprint }!!
        if (expected != fingerprint) {
            rejectedCertificate = true
            throw CertificateMismatchException(expected = expected, actual = fingerprint)
        }
        onCertificateSeen(fingerprint)
    }

    override fun checkClientTrusted(chain: Array<out X509Certificate>, authType: String) =
        throw CertificateException("Client certificates are not used")

    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()

    companion object {
        fun sha256(certificate: X509Certificate): String = MessageDigest.getInstance("SHA-256")
            .digest(certificate.encoded)
            .joinToString("") { "%02x".format(it) }
    }
}

class CertificateMismatchException(val expected: String, val actual: String) :
    CertificateException("TV certificate changed: expected $expected, got $actual")
