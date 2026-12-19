package com.lucaquaglio.telecomando.core.network.auth

import com.lucaquaglio.telecomando.core.network.TvCredentials
import io.ktor.client.plugins.api.Send
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.isSuccess
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/** A parsed `WWW-Authenticate: Digest ...` challenge. */
internal data class DigestChallenge(
    val realm: String,
    val nonce: String,
    val qop: String?,
    val opaque: String?,
    val algorithm: String?,
    val stale: Boolean,
) {
    companion object {
        private val PARAM = Regex("""(\w+)\s*=\s*(?:"([^"]*)"|([^,\s]*))""")

        fun parse(header: String): DigestChallenge? {
            val isDigest = header.trimStart().startsWith("Digest", ignoreCase = true)
            val params = PARAM.findAll(header.substringAfter(' ')).associate { match ->
                match.groupValues[1].lowercase() to match.groupValues[2].ifEmpty { match.groupValues[3] }
            }
            val nonce = params["nonce"]
            return if (!isDigest || nonce == null) {
                null
            } else {
                DigestChallenge(
                    realm = params["realm"].orEmpty(),
                    nonce = nonce,
                    qop = params["qop"]?.split(',')?.map(String::trim)?.firstOrNull { it == "auth" },
                    opaque = params["opaque"],
                    algorithm = params["algorithm"],
                    stale = params["stale"].equals("true", ignoreCase = true),
                )
            }
        }
    }
}

/** RFC 2617 MD5 digest, with `qop=auth` when the server offers it (Philips TVs do). */
internal object Digest {
    fun md5(text: String): String = MessageDigest.getInstance("MD5")
        .digest(text.toByteArray())
        .joinToString("") { "%02x".format(it) }

    @Suppress("LongParameterList")
    fun authorization(
        credentials: TvCredentials,
        challenge: DigestChallenge,
        method: String,
        uri: String,
        nonceCount: Int,
        cnonce: String,
    ): String {
        val ha1 = md5("${credentials.username}:${challenge.realm}:${credentials.password}")
        val ha2 = md5("$method:$uri")
        val nc = "%08x".format(nonceCount)
        val response = if (challenge.qop != null) {
            md5("$ha1:${challenge.nonce}:$nc:$cnonce:${challenge.qop}:$ha2")
        } else {
            md5("$ha1:${challenge.nonce}:$ha2")
        }
        return buildString {
            append("""Digest username="${credentials.username}", realm="${challenge.realm}", """)
            append("""nonce="${challenge.nonce}", uri="$uri", response="$response", algorithm=MD5""")
            if (challenge.qop != null) append(""", qop=${challenge.qop}, nc=$nc, cnonce="$cnonce"""")
            if (challenge.opaque != null) append(""", opaque="${challenge.opaque}"""")
        }
    }
}

internal class DigestAuthConfig {
    var credentials: () -> TvCredentials? = { null }

    /** The TV accepted a request signed with [credentials]. */
    var onAccepted: () -> Unit = {}
    var cnonce: () -> String = {
        ByteArray(8).also(SecureRandom()::nextBytes).joinToString("") { "%02x".format(it) }
    }
}

/**
 * HTTP digest auth that remembers the TV's nonce, so after the first challenge every request is signed up front.
 * That halves the round trips per key press compared with answering a 401 every time.
 */
internal val DigestAuth = createClientPlugin("JointSpaceDigestAuth", ::DigestAuthConfig) {
    val current = AtomicReference<NonceState?>(null)
    val config = pluginConfig

    on(Send) { request ->
        val credentials = config.credentials() ?: return@on proceed(request)
        val uri = request.url.build().encodedPathAndQuery
        val method = request.method.value

        val known = current.get()
        if (known != null) {
            request.headers[HttpHeaders.Authorization] =
                Digest.authorization(credentials, known.challenge, method, uri, known.next(), config.cnonce())
        }
        val call = proceed(request)
        if (call.response.status != HttpStatusCode.Unauthorized) {
            if (known != null && call.response.status.isSuccess()) config.onAccepted()
            return@on call
        }

        val fresh = call.response.headers[HttpHeaders.WWWAuthenticate]?.let(DigestChallenge::parse)
        // No challenge, or the same nonce rejected our answer: the credentials themselves are wrong.
        val sameNonceRejected = fresh != null && fresh.nonce == known?.challenge?.nonce && !fresh.stale
        if (fresh == null || sameNonceRejected) return@on call

        // Concurrent requests may bring back the same new nonce: share one counter so no nc value repeats.
        val state = current.updateAndGet { old ->
            if (old?.challenge?.nonce == fresh.nonce) old else NonceState(fresh)
        }!!
        request.headers[HttpHeaders.Authorization] =
            Digest.authorization(credentials, state.challenge, method, uri, state.next(), config.cnonce())
        proceed(request).also { if (it.response.status.isSuccess()) config.onAccepted() }
    }
}

/** The TV's current nonce and how many times it has been used; `nc` must grow by one per request. */
private class NonceState(val challenge: DigestChallenge) {
    private val count = AtomicInteger(0)

    fun next(): Int = count.incrementAndGet()
}
