package com.lucaquaglio.telecomando.feature.widget

import com.lucaquaglio.telecomando.core.data.ambilight.AmbilightSwitch
import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import com.lucaquaglio.telecomando.core.data.remote.KeySender
import com.lucaquaglio.telecomando.core.data.remote.TvKeySenders
import com.lucaquaglio.telecomando.core.data.remote.TvPower
import com.lucaquaglio.telecomando.core.model.PairedTv
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.audio.TvVolume
import com.lucaquaglio.telecomando.core.network.audio.volume
import com.lucaquaglio.telecomando.core.network.getOrNull
import com.lucaquaglio.telecomando.core.network.input.TvKey
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

/** The widget's keys. */
enum class QuickCommand { Power, VolumeDown, VolumeUp, Ambilight }

/** What the TV did with a [QuickCommand]. */
sealed interface QuickResult {
    data object TvOn : QuickResult

    data object TvOff : QuickResult

    data class Volume(val value: Int) : QuickResult

    data object Muted : QuickResult

    /** The TV took the key but didn't say what changed. */
    data object Sent : QuickResult

    data object AmbilightOn : QuickResult

    data object AmbilightOff : QuickResult

    data object NotConnected : QuickResult

    data object Failed : QuickResult
}

/** Runs one command from outside the app, always on the TV that was in use at the tap. */
class QuickRemote internal constructor(
    private val power: TvPower,
    private val keysOf: (PairedTv) -> KeySender,
    private val volume: suspend (PairedTv) -> TvVolume?,
    private val ambilight: suspend (PairedTv) -> Boolean?,
) {
    @Inject
    constructor(power: TvPower, connection: TvConnection, keys: TvKeySenders, ambilight: AmbilightSwitch) :
        this(power, keys::of, { connection.client(it)?.volume()?.getOrNull() }, ambilight::toggle)

    /** [state] is what [tv] has just answered, null if it hasn't. */
    suspend fun run(command: QuickCommand, tv: PairedTv, state: ConnectionState?): QuickResult = when {
        state == null -> QuickResult.NotConnected
        command == QuickCommand.Power -> togglePower(tv, state)
        state is ConnectionState.Standby -> QuickResult.TvOff
        command == QuickCommand.VolumeDown -> changeVolume(tv, TvKey.VolumeDown)
        command == QuickCommand.VolumeUp -> changeVolume(tv, TvKey.VolumeUp)
        else -> when (ambilight(tv)) {
            true -> QuickResult.AmbilightOn
            false -> QuickResult.AmbilightOff
            null -> QuickResult.Failed
        }
    }

    private suspend fun togglePower(tv: PairedTv, before: ConnectionState): QuickResult {
        power.toggle(before, keysOf(tv)::press)
        val after = power.connection.value
        return when {
            after.tv?.id != tv.id -> QuickResult.Failed
            after is ConnectionState.Connected && before is ConnectionState.Standby -> QuickResult.TvOn
            after is ConnectionState.Standby && before is ConnectionState.Connected -> QuickResult.TvOff
            else -> QuickResult.Failed
        }
    }

    private suspend fun changeVolume(tv: PairedTv, key: TvKey): QuickResult {
        val before = volume(tv)
        if (keysOf(tv).press(key) !is TvResult.Success) return QuickResult.Failed
        var after = volume(tv)
        // The TV may take a moment. At the end of the scale nothing changes: then show what there is.
        repeat(VOLUME_READS) {
            if (after == null || after == before) {
                delay(VOLUME_INTERVAL)
                after = volume(tv)
            }
        }
        return after?.let { if (it.muted) QuickResult.Muted else QuickResult.Volume(it.current) } ?: QuickResult.Sent
    }

    private companion object {
        const val VOLUME_READS = 3
        val VOLUME_INTERVAL = 200.milliseconds
    }
}
