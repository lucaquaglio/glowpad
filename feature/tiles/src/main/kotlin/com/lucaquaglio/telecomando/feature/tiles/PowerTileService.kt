package com.lucaquaglio.telecomando.feature.tiles

import com.lucaquaglio.telecomando.core.data.remote.KeySender
import com.lucaquaglio.telecomando.core.data.remote.TvPower
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Turns the TV off, or on from standby. */
@AndroidEntryPoint
class PowerTileService : TvTileService() {
    @Inject lateinit var power: TvPower

    @Inject lateinit var keys: KeySender

    override fun looks(): Flow<TileLook> = combine(power.connection, power.switching, access.granted, ::powerLook)

    override suspend fun onTap() = power.toggleOnceKnown(keys::press)
}
