package com.lucaquaglio.telecomando.core.network.tls

import java.security.MessageDigest
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import javax.net.ssl.X509TrustManager

/**
 * Trust on first use for the TV's self-signed certificate.
 *
 * Philips TVs serve HTTPS with a self-signed certificate that no CA vouches for, so the usual chain check can't
 * work. Instead the app records the SHA-256 fingerprint of the certificate it sees while pairing (when the user is
 * looking at the TV's PIN) and from then on accepts only that certificate.
 *
 * @param pinnedSha256 the fingerprint stored at pairing, or null while pairing.
 * @param onCertificateSeen called with the fingerprint of the presented certificate, so pairing can store it.
 */
class PinnedTrustManager(private val pinnedSha256: String?, private val onCertificateSeen: (String) -> Unit = {}) :
    X509TrustManager {
    /** True once this trust manager has refused a certificate that doesn't match the pin. */
    @Volatile
    var rejectedCertificate: Boolean = false
        private set

    override fun checkServerTrusted(chain: Array<out X509Certificate>, authType: String) {
        // No expiry check: TVs keep their self-signed certificate for years, and the pin is what we trust.
        val leaf = chain.firstOrNull() ?: throw CertificateException("The TV sent no certificate")
        val fingerprint = sha256(leaf)
        onCertificateSeen(fingerprint)
        if (pinnedSha256 != null && !pinnedSha256.equals(fingerprint, ignoreCase = true)) {
            rejectedCertificate = true
            throw CertificateMismatchException(expected = pinnedSha256, actual = fingerprint)
        }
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
