package com.lucaquaglio.telecomando.core.data.pairing

import android.os.Build
import com.lucaquaglio.telecomando.core.data.store.PairingStore
import com.lucaquaglio.telecomando.core.model.PairedTv
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.JointSpaceClientFactory
import com.lucaquaglio.telecomando.core.network.TvCredentials
import com.lucaquaglio.telecomando.core.network.TvEndpoint
import com.lucaquaglio.telecomando.core.network.TvError
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.pairing.PairingChallenge
import com.lucaquaglio.telecomando.core.network.pairing.PairingDevice
import com.lucaquaglio.telecomando.core.network.pairing.grantPairing
import com.lucaquaglio.telecomando.core.network.pairing.requestPairing
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Pairs this phone with a TV: ask it to show a PIN, then confirm the PIN the user typed. */
interface PairingRepository {
    /** Asks the TV at [host] to show a PIN. Calling it again replaces the previous attempt and PIN. */
    suspend fun start(host: String, name: String): TvResult<Unit>

    /** Sends [pin]; on success the TV is saved, with its certificate pinned, and becomes the current TV. */
    suspend fun confirm(pin: String): TvResult<PairedTv>

    /** Forgets an unfinished attempt and closes its connection. */
    suspend fun cancel()
}

/** Builds the client used during pairing; replaced in tests. */
fun interface PairingClientFactory {
    fun create(host: String, credentials: () -> TvCredentials?, onCertificateSeen: (String) -> Unit): JointSpaceClient
}

internal class DefaultPairingClientFactory @Inject constructor() : PairingClientFactory {
    // No stored pin yet: the trust manager pins the first certificate it sees for this attempt.
    override fun create(host: String, credentials: () -> TvCredentials?, onCertificateSeen: (String) -> Unit) =
        JointSpaceClientFactory.create(
            endpoint = TvEndpoint(host),
            credentials = credentials,
            pinnedCertificateSha256 = null,
            onCertificateSeen = onCertificateSeen,
        )
}

@Singleton
internal class DefaultPairingRepository @Inject constructor(
    private val store: PairingStore,
    private val clients: PairingClientFactory,
) : PairingRepository {
    private class Attempt(val host: String, val name: String, val device: PairingDevice, val client: JointSpaceClient) {
        @Volatile var challenge: PairingChallenge? = null

        @Volatile var certificate: String? = null
    }

    private val mutex = Mutex()
    private var attempt: Attempt? = null

    override suspend fun start(host: String, name: String): TvResult<Unit> = mutex.withLock {
        attempt?.client?.close()
        val device = PairingDevice(id = store.deviceId(), deviceName = deviceName())
        lateinit var next: Attempt
        val client = clients.create(
            host = host,
            credentials = { next.challenge?.let { TvCredentials(device.id, it.authKey) } },
            onCertificateSeen = { next.certificate = it },
        )
        next = Attempt(host, name, device, client)
        attempt = next
        when (val result = client.requestPairing(device)) {
            is TvResult.Success -> {
                next.challenge = result.value
                TvResult.Success(Unit)
            }
            is TvResult.Failure -> result
        }
    }

    override suspend fun confirm(pin: String): TvResult<PairedTv> = mutex.withLock {
        val current = attempt
        val challenge = current?.challenge ?: return@withLock TvResult.Failure(TvError.PairingRefused(NOT_STARTED))
        when (val result = current.client.grantPairing(current.device, challenge, pin)) {
            is TvResult.Failure -> result
            is TvResult.Success -> {
                val certificate = current.certificate
                    ?: return@withLock TvResult.Failure(TvError.Protocol("The TV's certificate was not seen"))
                val tv = PairedTv(current.host, current.name, current.device.id, challenge.authKey, certificate)
                store.save(tv)
                current.client.close()
                attempt = null
                TvResult.Success(tv)
            }
        }
    }

    override suspend fun cancel() = mutex.withLock {
        attempt?.client?.close()
        attempt = null
    }

    private fun deviceName(): String = listOf(Build.MANUFACTURER, Build.MODEL)
        .filterNot { it.isNullOrBlank() }
        .joinToString(" ")
        .ifBlank { "Android phone" }

    private companion object {
        const val NOT_STARTED = "NOT_STARTED"
    }
}
