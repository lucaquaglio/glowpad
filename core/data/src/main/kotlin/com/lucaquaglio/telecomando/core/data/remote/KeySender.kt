package com.lucaquaglio.telecomando.core.data.remote

import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvError
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.input.TvKey
import com.lucaquaglio.telecomando.core.network.input.press
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Sends remote keys to the current TV. */
fun interface KeySender {
    suspend fun press(key: TvKey): TvResult<Unit>
}

/**
 * Sends keys one at a time, in the order they were pressed: three quick taps on Down must move the TV's focus
 * three times, not race each other. Goes through [TvConnection]'s client, so it reuses its pinned TLS connection.
 */
@Singleton
class ConnectionKeySender internal constructor(private val client: () -> JointSpaceClient?) : KeySender {
    @Inject
    internal constructor(connection: TvConnection) : this(connection::client)

    private val order = Mutex()

    override suspend fun press(key: TvKey): TvResult<Unit> = order.withLock {
        val current = client() ?: return@withLock TvResult.Failure(TvError.Offline)
        current.press(key)
    }
}
