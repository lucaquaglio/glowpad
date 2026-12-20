package com.lucaquaglio.glowpad.core.data.pairing

import android.os.Build
import android.util.Log
import com.lucaquaglio.glowpad.core.data.store.PairingStore
import com.lucaquaglio.glowpad.core.model.PairedTv
import com.lucaquaglio.glowpad.core.network.JointSpaceClient
import com.lucaquaglio.glowpad.core.network.JointSpaceClientFactory
import com.lucaquaglio.glowpad.core.network.TvCredentials
import com.lucaquaglio.glowpad.core.network.TvEndpoint
import com.lucaquaglio.glowpad.core.network.TvError
import com.lucaquaglio.glowpad.core.network.TvResult
import com.lucaquaglio.glowpad.core.network.pairing.PairingChallenge
import com.lucaquaglio.glowpad.core.network.pairing.PairingDevice
import com.lucaquaglio.glowpad.core.network.pairing.grantPairing
import com.lucaquaglio.glowpad.core.network.pairing.requestPairing
import com.lucaquaglio.glowpad.core.network.power.powerState
import java.io.IOException
import java.security.GeneralSecurityException
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Pairs this phone with a TV: ask it to show a PIN, then confirm the PIN the user typed. */
interface PairingRepository {
    /**
     * Asks the TV at [host] to show a PIN and returns this attempt's id. Calling it again replaces the previous
     * attempt and its PIN.
     */
    suspend fun start(host: String, name: String): TvResult<Long>

    /**
     * Sends [pin]; on success the TV is saved, with its certificate pinned, and becomes the current TV. If only
     * the save failed ([TvError.Storage]), calling it again retries the save without asking the TV again.
     */
    suspend fun confirm(pin: String): TvResult<PairedTv>

    /** True when [host] is the current TV and was paired at or after [sinceMillis]. */
    suspend fun isPairedSince(host: String, sinceMillis: Long): Boolean

    /** Forgets attempt [id], if it is still the current one, and closes its connection. Safe from any thread. */
    fun cancel(id: Long)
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
    private class Attempt(
        val id: Long,
        val host: String,
        val name: String,
        val device: PairingDevice,
        val client: JointSpaceClient,
    ) {
        @Volatile var challenge: PairingChallenge? = null

        @Volatile var certificate: String? = null

        /** Set once the TV granted the pairing, so a failed save can be retried without a new PIN. */
        @Volatile var granted: PairedTv? = null
    }

    private val mutex = Mutex()
    private val attempt = AtomicReference<Attempt?>(null)
    private val ids = AtomicLong()

    override suspend fun start(host: String, name: String): TvResult<Long> = mutex.withLock {
        attempt.getAndSet(null)?.client?.close()
        val device = PairingDevice(id = newDeviceId(), deviceName = deviceName())
        lateinit var next: Attempt
        val client = clients.create(
            host = host,
            credentials = { next.challenge?.let { TvCredentials(device.id, it.authKey) } },
            onCertificateSeen = { next.certificate = it },
        )
        next = Attempt(ids.incrementAndGet(), host, name, device, client)
        attempt.set(next)
        when (val result = client.requestPairing(device)) {
            is TvResult.Success -> {
                next.challenge = result.value
                Log.i(TAG, "The TV shows a code, valid for ${result.value.timeoutSeconds} s")
                TvResult.Success(next.id)
            }
            is TvResult.Failure -> {
                Log.w(TAG, "The TV showed no code: ${result.error}")
                result
            }
        }
    }

    override suspend fun confirm(pin: String): TvResult<PairedTv> = mutex.withLock {
        val current = attempt.get()
        val challenge = current?.challenge ?: return@withLock TvResult.Failure(TvError.PairingRefused(NOT_STARTED))
        val tv = current.granted ?: when (val result = current.client.grantPairing(current.device, challenge, pin)) {
            is TvResult.Failure -> {
                Log.w(TAG, "The TV did not confirm the code: ${result.error}")
                return@withLock result
            }
            is TvResult.Success -> {
                // Some refusals only show up now: without this check the app would open a remote that can't work.
                val check = current.client.powerState()
                if (check is TvResult.Failure) Log.w(TAG, "First request after pairing: ${check.error}")
                if (check == TvResult.Failure(TvError.Unauthorized)) {
                    return@withLock TvResult.Failure(TvError.Unauthorized)
                }
                val certificate = current.certificate
                    ?: return@withLock TvResult.Failure(TvError.Protocol("The TV's certificate was not seen"))
                PairedTv(
                    host = current.host,
                    name = current.name,
                    deviceId = current.device.id,
                    authKey = challenge.authKey,
                    certificateSha256 = certificate,
                    pairedAtMillis = System.currentTimeMillis(),
                ).also { current.granted = it }
            }
        }
        storage { store.save(tv) } ?: return@withLock TvResult.Failure(TvError.Storage)
        if (attempt.compareAndSet(current, null)) current.client.close()
        Log.i(TAG, "Paired and saved")
        TvResult.Success(tv)
    }

    override suspend fun isPairedSince(host: String, sinceMillis: Long): Boolean =
        storage { store.currentTv.first() }?.let { it.host == host && it.pairedAtMillis >= sinceMillis } == true

    override fun cancel(id: Long) {
        val current = attempt.get() ?: return
        if (current.id == id && attempt.compareAndSet(current, null)) current.client.close()
    }

    /** Runs a store call; null means the phone couldn't read or write the pairing (disk, Keystore). */
    private suspend fun <T> storage(block: suspend () -> T): T? = try {
        block()
    } catch (e: IOException) {
        Log.w(TAG, "Pairing storage failed", e)
        null
    } catch (e: GeneralSecurityException) {
        Log.w(TAG, "Pairing storage failed", e)
        null
    }

    /**
     * A new id for every pairing. A 65OLED803 granted a second pairing to an id and then refused its new key, as if
     * it had kept the first one.
     */
    private fun newDeviceId() = UUID.randomUUID().toString().replace("-", "").take(DEVICE_ID_LENGTH)

    private fun deviceName(): String = listOf(Build.MANUFACTURER, Build.MODEL)
        .filterNot { it.isNullOrBlank() }
        .joinToString(" ")
        .ifBlank { "Android phone" }

    private companion object {
        const val TAG = "Pairing"
        const val NOT_STARTED = "NOT_STARTED"
        const val DEVICE_ID_LENGTH = 16
    }
}
