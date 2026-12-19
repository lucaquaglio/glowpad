package com.lucaquaglio.telecomando.core.data.store

import com.lucaquaglio.telecomando.core.model.PairedTv
import kotlinx.coroutines.flow.Flow

/**
 * Every TV this phone is paired with, at most one per address. Changes throw [java.io.IOException] or
 * [java.security.GeneralSecurityException] if the phone can't save them.
 */
interface PairedTvs {
    /** In the order they were paired. */
    val all: Flow<List<PairedTv>>

    /** Makes the TV at [host] the one the remote talks to. */
    suspend fun select(host: String)

    suspend fun rename(host: String, name: String)

    /** Drops the TV's credentials from this phone. If it was the current TV, the first one left takes its place. */
    suspend fun forget(host: String)

    /** [tv] now answers at [host]. Another TV remembered there has moved too, so it takes the old address. */
    suspend fun move(tv: PairedTv, host: String)
}

internal fun StoredPairings.select(host: String): StoredPairings =
    if (tvs.any { it.host == host }) copy(currentHost = host) else this

internal fun StoredPairings.rename(host: String, name: String): StoredPairings =
    copy(tvs = tvs.map { if (it.host == host) it.copy(name = name) else it })

internal fun StoredPairings.forget(host: String): StoredPairings {
    val left = tvs.filterNot { it.host == host }
    return copy(tvs = left, currentHost = if (currentHost == host) left.firstOrNull()?.host else currentHost)
}

internal fun StoredPairings.move(tv: PairedTv, host: String): StoredPairings {
    // Forgotten or paired again while it was being looked for: nothing to move.
    if (host == tv.host || tvs.none { it.host == tv.host && it.authKey == tv.authKey }) return this
    val swapped = mapOf(tv.host to host, host to tv.host)
    return copy(
        tvs = tvs.map { it.copy(host = swapped[it.host] ?: it.host) },
        currentHost = swapped[currentHost] ?: currentHost,
    )
}
