package com.lucaquaglio.glowpad.core.data.remote

import com.lucaquaglio.glowpad.core.model.PairedTv
import com.lucaquaglio.glowpad.core.network.wake.MagicPacket
import javax.inject.Inject

/** Sends Wake-on-LAN packets to a TV in deep standby; replaced in tests. */
fun interface TvWaker {
    /** True if a packet went out, which says nothing about whether the TV heard it. */
    suspend fun wake(tv: PairedTv): Boolean
}

internal class MagicPacketWaker @Inject constructor() : TvWaker {
    override suspend fun wake(tv: PairedTv): Boolean =
        tv.macAddresses.isNotEmpty() && MagicPacket.send(tv.macAddresses, tv.host)
}
