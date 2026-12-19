package com.lucaquaglio.telecomando.core.data.remote

import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.app.TvComponent
import com.lucaquaglio.telecomando.core.network.app.TvIntent
import com.lucaquaglio.telecomando.core.network.app.launch
import com.lucaquaglio.telecomando.core.network.channel.TvChannel
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update

internal const val TV_APP = "org.droidtv.playtv"
private const val MEDIA_APP = "org.droidtv.contentexplorer"

/** What the TV can show besides apps, with the TV app each one appears in. */
enum class TvInput(val packageName: String, internal val hdmi: Int? = null) {
    Tv(TV_APP),
    Hdmi1(TV_APP, hdmi = 1),
    Hdmi2(TV_APP, hdmi = 2),
    Hdmi3(TV_APP, hdmi = 3),
    Hdmi4(TV_APP, hdmi = 4),
    Usb(MEDIA_APP),
}

/** Switches the current TV's input. */
interface InputSelector {
    /**
     * The input the TV shows, as far as it can be known: the TV only says which app is in front, and channels and
     * HDMI share one. So this is the last input selected here, until the TV moves to something else.
     */
    val active: Flow<TvInput?>

    /** True if the TV accepted the request; the picture can take a few seconds to follow. */
    suspend fun select(input: TvInput): Boolean
}

/** JointSPACE has no call for inputs, so HDMI goes through the search of the TV's Assistant (see ADR 0001). */
@Singleton
class ConnectionInputSelector internal constructor(
    private val commands: CommandQueue,
    private val live: StateFlow<LiveValues>,
    private val time: TimeSource,
    private val client: () -> JointSpaceClient?,
) : InputSelector {
    @Inject
    internal constructor(commands: CommandQueue, live: TvLiveValues, connection: TvConnection) :
        this(commands, live.values, TimeSource.Monotonic, connection::client)

    private class Choice(
        val input: TvInput,
        val tv: JointSpaceClient,
        /** The last channel when an input was picked: the TV keeps naming it until it goes to another one. */
        val channel: TvChannel?,
        val settled: TimeMark,
    )

    private val choice = MutableStateFlow<Choice?>(null)

    override val active: Flow<TvInput?> =
        combine(choice, live) { chosen, now -> Triple(chosen, now.app, now.channel) }
            .distinctUntilChanged()
            .transformLatest { (chosen, app, channel) ->
                val current = chosen?.takeIf { it.tv === client() }?.input
                emit(current ?: TvInput.Usb.takeIf { app == MEDIA_APP })
                if (chosen != null && chosen.isRetuned(channel)) {
                    choice.compareAndSet(chosen, null)
                } else if (chosen != null && app != null && app != chosen.input.packageName) {
                    // Right after the choice the old app, then the Assistant, are in front for a moment.
                    delay(-chosen.settled.elapsedNow())
                    choice.compareAndSet(chosen, null)
                }
            }
            .distinctUntilChanged()

    override suspend fun select(input: TvInput): Boolean = commands.inOrder(client, false) { tv ->
        val accepted = tv.launch(input.intent()) is TvResult.Success
        if (accepted) choice.value = Choice(input, tv, live.value.channel, time.markNow() + SETTLE)
        accepted
    }

    /** A channel key was sent: the TV is back on a channel, maybe the one it names already. */
    internal fun leaveHdmi() = choice.update { it?.takeIf { chosen -> chosen.input.hdmi == null } }

    private fun Choice.isRetuned(now: TvChannel?) =
        input.hdmi != null && channel != null && now != null && now != channel

    private fun TvInput.intent(): TvIntent = when {
        hdmi != null -> search("HDMI $hdmi")
        this == TvInput.Usb -> TvIntent(TvComponent(MEDIA_APP, "$MEDIA_APP.MainActivity"), ACTION_MAIN)
        else -> TvIntent(TvComponent(TV_APP, "$TV_APP.PlayTvActivity"), ACTION_MAIN)
    }

    /** The exact request tried on the 65OLED803, odd action included. */
    private fun search(query: String) = TvIntent(
        component = TvComponent(ASSISTANT, SEARCH),
        action = "Intent { act=android.intent.action.ASSIST cmp=$ASSISTANT/$SEARCH flg=0x10200000 }",
        extras = mapOf("query" to query),
    )

    private companion object {
        const val ACTION_MAIN = "android.intent.action.MAIN"
        const val ASSISTANT = "com.google.android.katniss"
        const val SEARCH = "com.google.android.apps.tvsearch.app.launch.trampoline.SearchActivityTrampoline"

        /** HDMI 1 took 2.3 s on the 65OLED803. */
        val SETTLE = 8.seconds
    }
}
