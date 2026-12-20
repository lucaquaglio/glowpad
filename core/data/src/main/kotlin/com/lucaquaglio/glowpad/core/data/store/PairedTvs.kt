package com.lucaquaglio.glowpad.core.data.store

import com.lucaquaglio.glowpad.core.model.PairedTv
import kotlinx.coroutines.flow.Flow

/**
 * Every TV this phone is paired with, told apart by [PairedTv.id]: two can have the same address for a while, when one
 * of them has moved. Changes throw [java.io.IOException] or [java.security.GeneralSecurityException] if the phone
 * can't save them.
 */
interface PairedTvs {
    /** In the order they were paired. */
    val all: Flow<List<PairedTv>>

    /** Makes a TV the one the remote talks to. */
    suspend fun select(id: String)

    suspend fun rename(id: String, name: String)

    /** Drops the TV's credentials from this phone. If it was the current TV, the first one left takes its place. */
    suspend fun forget(id: String)

    /** The TV now answers at [host]. */
    suspend fun move(id: String, host: String)
}

internal val StoredPairings.current: StoredTv?
    get() = tvs.firstOrNull { it.id == currentId }
        // Saved by a version that remembered the address.
        ?: tvs.firstOrNull { currentId == null && it.host == currentHost }

/** Replaces an earlier pairing with the same TV; another TV that had this address has moved, so it is kept. */
internal fun StoredPairings.save(tv: StoredTv): StoredPairings = copy(
    tvs = tvs.filterNot { it.host == tv.host && it.certificateSha256 == tv.certificateSha256 } + tv,
    currentId = tv.id,
)

internal fun StoredPairings.select(id: String): StoredPairings =
    if (tvs.any { it.id == id }) copy(currentId = id) else this

internal fun StoredPairings.rename(id: String, name: String): StoredPairings =
    copy(tvs = tvs.map { if (it.id == id) it.copy(name = name) else it })

internal fun StoredPairings.forget(id: String): StoredPairings {
    val left = tvs.filterNot { it.id == id }
    return copy(tvs = left, currentId = (current?.takeIf { it.id != id } ?: left.firstOrNull())?.id)
}

internal fun StoredPairings.move(id: String, host: String): StoredPairings =
    copy(tvs = tvs.map { if (it.id == id) it.copy(host = host) else it }, currentId = current?.id)

internal fun StoredPairings.rememberMacAddresses(id: String, macs: List<String>): StoredPairings =
    copy(tvs = tvs.map { if (it.id == id) it.copy(macAddresses = macs) else it }, currentId = current?.id)
