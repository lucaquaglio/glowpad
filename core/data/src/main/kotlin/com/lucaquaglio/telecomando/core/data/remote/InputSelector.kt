package com.lucaquaglio.telecomando.core.data.remote

import com.lucaquaglio.telecomando.core.data.connection.TvConnection
import com.lucaquaglio.telecomando.core.network.JointSpaceClient
import com.lucaquaglio.telecomando.core.network.TvResult
import com.lucaquaglio.telecomando.core.network.app.TvComponent
import com.lucaquaglio.telecomando.core.network.app.TvIntent
import com.lucaquaglio.telecomando.core.network.app.currentActivity
import com.lucaquaglio.telecomando.core.network.app.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private const val TV_APP = "org.droidtv.playtv"
private const val MEDIA_APP = "org.droidtv.contentexplorer"

/** What the TV can show besides apps, with the TV app each one appears in. */
enum class TvInput(internal val packageName: String) {
    Tv(TV_APP),
    Hdmi1(TV_APP),
    Hdmi2(TV_APP),
    Hdmi3(TV_APP),
    Hdmi4(TV_APP),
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
    private val time: TimeSource,
    private val client: () -> JointSpaceClient?,
) : InputSelector {
    @Inject
    internal constructor(commands: CommandQueue, connection: TvConnection) :
        this(commands, TimeSource.Monotonic, connection::client)

    private class Choice(val input: TvInput, val tv: JointSpaceClient, val settled: TimeMark)

    private val choice = MutableStateFlow<Choice?>(null)
    private val foreground = MutableStateFlow<String?>(null)

    override val active: Flow<TvInput?> = channelFlow {
        launch {
            while (true) {
                check()
                delay(INTERVAL)
            }
        }
        combine(choice, foreground) { chosen, app -> chosen?.input ?: TvInput.Usb.takeIf { app == MEDIA_APP } }
            .distinctUntilChanged()
            .collect { send(it) }
    }

    override suspend fun select(input: TvInput): Boolean = commands.inOrder {
        val tv = client()
        val accepted = tv != null && tv.launch(input.intent()) is TvResult.Success
        if (tv != null && accepted) choice.value = Choice(input, tv, time.markNow() + SETTLE)
        accepted
    }

    /** Forget the choice once the TV shows another app; right after it, the Assistant is in front for a moment. */
    private suspend fun check() {
        val tv = client()
        val before = choice.value
        val app = (tv?.currentActivity() as? TvResult.Success)?.value?.packageName
        if (app != null) foreground.value = app
        val gone = before != null &&
            (before.tv !== tv || app != null && app != before.input.packageName && before.settled.hasPassedNow())
        // Not if another input was selected while the TV was answering.
        if (gone) choice.compareAndSet(before, null)
    }

    private fun TvInput.intent(): TvIntent = when (this) {
        TvInput.Tv -> TvIntent(TvComponent(TV_APP, "$TV_APP.PlayTvActivity"), ACTION_MAIN)
        TvInput.Hdmi1 -> search("HDMI 1")
        TvInput.Hdmi2 -> search("HDMI 2")
        TvInput.Hdmi3 -> search("HDMI 3")
        TvInput.Hdmi4 -> search("HDMI 4")
        TvInput.Usb -> TvIntent(TvComponent(MEDIA_APP, "$MEDIA_APP.MainActivity"), ACTION_MAIN)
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
        val INTERVAL = 2.seconds

        /** HDMI 1 took 2.3 s on the 65OLED803. */
        val SETTLE = 8.seconds
    }
}
