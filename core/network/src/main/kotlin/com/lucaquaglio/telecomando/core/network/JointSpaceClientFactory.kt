package com.lucaquaglio.telecomando.core.network

import com.lucaquaglio.telecomando.core.network.tls.PinnedTrustManager
import io.ktor.client.engine.okhttp.OkHttp
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext

/** Builds production [JointSpaceClient]s on OkHttp, with the TV's certificate pinned. */
object JointSpaceClientFactory {
    /**
     * @param pinnedCertificateSha256 fingerprint stored at pairing; null only while pairing.
     * @param onCertificateSeen receives the fingerprint the TV presents (used by pairing to store it).
     */
    fun create(
        endpoint: TvEndpoint,
        credentials: () -> TvCredentials?,
        pinnedCertificateSha256: String?,
        onCertificateSeen: (String) -> Unit = {},
        timeouts: JointSpaceClient.Timeouts = JointSpaceClient.Timeouts(),
    ): JointSpaceClient {
        val trustManager = PinnedTrustManager(pinnedCertificateSha256, onCertificateSeen)
        val sslContext = SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustManager), null) }
        val engine = OkHttp.create {
            config {
                sslSocketFactory(sslContext.socketFactory, trustManager)
                // The TV's certificate names neither its IP nor a hostname; the pin above is what we verify.
                hostnameVerifier { _, _ -> true }
                // A silent retry could resend a key press the TV already acted on (VolumeUp twice).
                retryOnConnectionFailure(false)
                connectionPool(okhttp3.ConnectionPool(2, 5, TimeUnit.MINUTES))
            }
        }
        return JointSpaceClient(endpoint, engine, credentials, timeouts, ownsEngine = true) {
            trustManager.rejectedCertificate
        }
    }
}
