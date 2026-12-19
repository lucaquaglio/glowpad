package com.lucaquaglio.telecomando.core.data.connection

import android.util.Log
import com.lucaquaglio.telecomando.core.data.discovery.TvDiscovery
import com.lucaquaglio.telecomando.core.data.store.PairedTvs
import com.lucaquaglio.telecomando.core.model.PairedTv
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.power.powerState
import java.io.IOException
import java.security.GeneralSecurityException
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.withTimeoutOrNull

/** Looks for a paired TV that stopped answering. */
fun interface TvFinder {
    /** Searches the network once; if [tv] answers at another address, remembers that address. */
    suspend fun find(tv: PairedTv)
}

/**
 * A TV gets a new address when the router hands out another one, or when it goes from Wi-Fi to cable. It is the same
 * TV only if it shows the certificate pinned at pairing and accepts this phone's credentials, not if it answers
 * without asking for them. The client checks the certificate first, so they are never offered to another device.
 */
internal class NetworkTvFinder @Inject constructor(
    private val discovery: TvDiscovery,
    private val clients: TvClientFactory,
    private val tvs: PairedTvs,
) : TvFinder {
    override suspend fun find(tv: PairedTv) {
        val tried = mutableSetOf(tv.host)
        val host = withTimeoutOrNull(SEARCH_TIME) {
            discovery.discover()
                .transform { found -> found.map { it.host }.filter(tried::add).forEach { emit(it) } }
                .firstOrNull { tv.answersAt(it) }
        } ?: return
        try {
            tvs.move(tv.id, host)
        } catch (e: IOException) {
            Log.w(TAG, "The TV's new address can't be saved", e)
        } catch (e: GeneralSecurityException) {
            Log.w(TAG, "The TV's new address can't be saved", e)
        }
    }

    private suspend fun PairedTv.answersAt(host: String): Boolean =
        clients.create(copy(host = host)).use { it.powerState() is TvResult.Success && it.authenticated }

    private companion object {
        const val TAG = "TvFinder"
        val SEARCH_TIME = 10.seconds
    }
}
