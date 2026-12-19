package com.lucaquaglio.telecomando.feature.tiles

import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.remote.TvKeySenders
import com.lucaquaglio.telecomando.core.data.remote.TvPower
import com.lucaquaglio.telecomando.core.model.PairedTv
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Turns the TV off, or on from standby. */
@AndroidEntryPoint
class PowerTileService : TvTileService() {
    @Inject lateinit var power: TvPower

    @Inject lateinit var keys: TvKeySenders

    override fun looks(): Flow<TileLook> = combine(power.connection, power.switching, access.granted, ::powerLook)

    override suspend fun onTap(tv: PairedTv, state: ConnectionState) = power.toggle(state, keys.of(tv)::press)
}
