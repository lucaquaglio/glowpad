package com.lucaquaglio.telecomando.core.data.ambilight

import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import com.lucaquaglio.telecomando.core.data.remote.CommandQueue
import com.lucaquaglio.telecomando.core.model.PairedTv
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Ambilight on and off with one key. */
@Singleton
class AmbilightSwitch internal constructor(private val ambilightOf: (PairedTv) -> AmbilightRepository) {
    @Inject
    internal constructor(commands: CommandQueue, connection: TvConnection) :
        this({ tv -> ConnectionAmbilightRepository(commands) { connection.client(tv) } })

    /** A second tap must see what the first one did, not the mode from before both. */
    private val oneAtATime = Mutex()

    /** The TV doesn't go back by itself to the mode it had before it was turned off. */
    private val last = ConcurrentHashMap<String, AmbilightMode>()

    /** True if it's on now, false if it's off, null if [tv] didn't do it or is no longer the one in use. */
    suspend fun toggle(tv: PairedTv): Boolean? = oneAtATime.withLock {
        val ambilight = ambilightOf(tv)
        val now = ambilight.mode() ?: return@withLock null
        val wanted = if (now == AmbilightMode.Off) last[tv.id] ?: AmbilightMode.FollowVideo else AmbilightMode.Off
        // Other can't be set again.
        if (now != AmbilightMode.Off && now != AmbilightMode.Other) last[tv.id] = now
        if (ambilight.setMode(wanted)) wanted != AmbilightMode.Off else null
    }
}
