package com.lucaquaglio.telecomando.feature.widget

import com.lucaquaglio.telecomando.core.data.ambilight.AmbilightSwitch
import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.data.connection.firstAnswer
import com.lucaquaglio.telecomando.core.data.remote.KeySender
import com.lucaquaglio.telecomando.core.data.remote.LiveValues
import com.lucaquaglio.telecomando.core.data.remote.TvLiveValues
import com.lucaquaglio.telecomando.core.data.remote.TvPower
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.input.TvKey
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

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

/** Runs one command from outside the app, where the TV's state may not be known yet. */
class QuickRemote internal constructor(
    private val power: TvPower,
    private val live: StateFlow<LiveValues>,
    private val refreshLive: () -> Unit,
    private val keys: KeySender,
    private val ambilight: suspend () -> Boolean?,
) {
    @Inject
    constructor(power: TvPower, live: TvLiveValues, keys: KeySender, ambilight: AmbilightSwitch) :
        this(power, live.values, live::refresh, keys, ambilight::toggle)

    suspend fun run(command: QuickCommand): QuickResult {
        val before = power.connection.firstAnswer()
        return when {
            before == null -> QuickResult.NotConnected
            command == QuickCommand.Power -> togglePower(before)
            before is ConnectionState.Standby -> QuickResult.TvOff
            command == QuickCommand.VolumeDown -> changeVolume(TvKey.VolumeDown)
            command == QuickCommand.VolumeUp -> changeVolume(TvKey.VolumeUp)
            else -> when (ambilight()) {
                true -> QuickResult.AmbilightOn
                false -> QuickResult.AmbilightOff
                null -> QuickResult.Failed
            }
        }
    }

    private suspend fun togglePower(before: ConnectionState): QuickResult {
        power.toggle(keys::press)
        val after = power.connection.value
        return when {
            after is ConnectionState.Connected && before !is ConnectionState.Connected -> QuickResult.TvOn
            after is ConnectionState.Standby && before !is ConnectionState.Standby -> QuickResult.TvOff
            else -> QuickResult.Failed
        }
    }

    private suspend fun changeVolume(key: TvKey): QuickResult {
        val before = live.value.volume
        if (keys.press(key) !is TvResult.Success) return QuickResult.Failed
        refreshLive()
        // At the end of the scale, and for the first value read, nothing changes: show what there is.
        val after = withTimeoutOrNull(VOLUME_TIMEOUT) { live.first { it.volume != null && it.volume != before } }
        val volume = (after ?: live.value).volume
        return when {
            volume == null -> QuickResult.Sent
            volume.muted -> QuickResult.Muted
            else -> QuickResult.Volume(volume.current)
        }
    }

    private companion object {
        val VOLUME_TIMEOUT = 2.seconds
    }
}
