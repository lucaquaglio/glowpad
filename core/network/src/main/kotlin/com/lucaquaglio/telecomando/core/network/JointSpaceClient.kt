package com.lucaquaglio.telecomando.core.network

import com.lucaquaglio.telecomando.core.network.auth.DigestAuth
import com.lucaquaglio.telecomando.core.network.model.JointSpaceSystem
import com.lucaquaglio.telecomando.core.network.model.KeyRequest
import com.lucaquaglio.telecomando.core.network.tls.CertificateMismatchException
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Low-level JointSPACE v6 client for one TV. Every call returns a [TvResult]; nothing throws except cancellation.
 * Feature-specific endpoints are added as extension functions in their own files.
 */
class JointSpaceClient(
    val endpoint: TvEndpoint,
    private val engine: HttpClientEngine,
    credentials: () -> TvCredentials?,
    timeouts: Timeouts = Timeouts(),
    /** True when this client created [engine] and must close it; Ktor never closes an engine passed in. */
    private val ownsEngine: Boolean = false,
    @PublishedApi internal val certificateRejected: () -> Boolean = { false },
) : AutoCloseable {

    /** Connect fails fast so an unreachable TV shows as offline quickly; requests get a little longer. */
    data class Timeouts(val connectMillis: Long = 2_000, val requestMillis: Long = 4_000)

    /** True once the TV has accepted these credentials; a TV may answer some requests without asking for them. */
    @Volatile
    var authenticated: Boolean = false
        private set

    @PublishedApi
    internal val http = HttpClient(engine) {
        expectSuccess = false
        install(DigestAuth) {
            this.credentials = credentials
            onAccepted = { authenticated = true }
        }
        install(ContentNegotiation) {
            json(JointSpaceJson)
            // Some firmware labels JSON responses as text/plain.
            json(JointSpaceJson, ContentType.Text.Plain)
        }
        install(HttpTimeout) {
            connectTimeoutMillis = timeouts.connectMillis
            requestTimeoutMillis = timeouts.requestMillis
            socketTimeoutMillis = timeouts.requestMillis
        }
        defaultRequest { url(endpoint.baseUrl) }
    }

    /** GET [path] (relative to `/6/`) and decode the JSON body. */
    suspend inline fun <reified T> get(path: String): TvResult<T> = call {
        val response = http.get(path)
        response.requireSuccess()
        response.body<T>()
    }

    /** POST [body] as JSON to [path] and ignore the response body. */
    suspend inline fun <reified B : Any> post(path: String, body: B): TvResult<Unit> = call {
        http.post(path) {
            contentType(ContentType.Application.Json)
            setBody(body)
        }.requireSuccess()
    }

    /** POST [body] as JSON to [path] and decode the JSON response. */
    suspend inline fun <reified B : Any, reified T> postForResult(path: String, body: B): TvResult<T> = call {
        val response = http.post(path) {
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        response.requireSuccess()
        response.body<T>()
    }

    /** `GET system`: name, API version and features. Answers without auth, so it also works for discovery. */
    suspend fun system(): TvResult<JointSpaceSystem> = get("system")

    /** `POST input/key`: one remote control key press, e.g. `CursorUp`, `Confirm`, `VolumeUp`. */
    suspend fun sendKey(key: String): TvResult<Unit> = post("input/key", KeyRequest(key))

    override fun close() {
        http.close()
        if (ownsEngine) engine.close()
    }

    @PublishedApi
    internal fun HttpResponse.requireSuccess() {
        when {
            status == HttpStatusCode.Unauthorized -> throw TvException(TvError.Unauthorized)
            !status.isSuccess() -> throw TvException(TvError.Http(status.value))
        }
    }

    /** The one place where exceptions from Ktor, OkHttp and the JVM become [TvError]s. */
    @Suppress("TooGenericExceptionCaught")
    @PublishedApi
    internal suspend inline fun <T> call(block: () -> T): TvResult<T> = try {
        TvResult.Success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: TvException) {
        TvResult.Failure(e.error)
    } catch (e: Exception) {
        // OkHttp may try another route after a failed handshake and report that failure instead, so the trust
        // manager's own record is the reliable signal that the certificate was refused.
        TvResult.Failure(if (certificateRejected()) TvError.CertificateMismatch else e.toTvError())
    }
}

/** Philips TVs mix unknown fields and odd casing into their JSON; be lenient on read, strict on write. */
val JointSpaceJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
    explicitNulls = false
    encodeDefaults = true
}

@PublishedApi
internal fun Throwable.toTvError(): TvError {
    val chain = generateSequence(this) { it.cause }.flatMap { sequenceOf(it) + it.suppressed }.toList()
    return chain.firstNotNullOfOrNull(::classify)
        ?: when {
            chain.any { it is SSLException } -> TvError.Protocol("TLS handshake failed: $message")
            chain.any { it is IOException } -> TvError.Offline
            else -> TvError.Protocol(message ?: this::class.simpleName.orEmpty())
        }
}

/** A connect timeout means nothing answered (a sleeping TV); a read timeout means the TV answered too slowly. */
private fun classify(cause: Throwable): TvError? = when (cause) {
    is CertificateMismatchException -> TvError.CertificateMismatch
    is ConnectTimeoutException, is ConnectException, is NoRouteToHostException, is UnknownHostException ->
        TvError.Offline
    is HttpRequestTimeoutException, is SocketTimeoutException, is java.net.SocketTimeoutException -> TvError.Timeout
    is SerializationException -> TvError.Protocol(cause.message ?: "Unexpected response")
    else -> null
}
