package com.lucaquaglio.telecomando.core.data.remote

import com.lucaquaglio.telecomando.core.network.app.TvApp
import com.lucaquaglio.telecomando.core.network.channel.TvChannel
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

private const val LAUNCHER = "com.google.android.tvlauncher"

/** What's on the TV's screen. */
sealed interface NowPlaying {
    data class Channel(val channel: TvChannel) : NowPlaying

    data class Hdmi(val number: Int) : NowPlaying

    /** [label] is the name the TV gives the app. */
    data class App(val label: String) : NowPlaying

    data object Home : NowPlaying
}

/**
 * Follows what the TV shows; null when it can't be told. The TV doesn't say when it shows an HDMI input, so one picked
 * with the TV's own remote looks like the last channel (see [InputSelector.active]).
 */
@Singleton
class TvNowPlaying internal constructor(live: Flow<LiveValues>, input: Flow<TvInput?>, apps: Flow<List<TvApp>>) {
    @Inject
    constructor(live: TvLiveValues, inputs: InputSelector, apps: TvApps) : this(live.values, inputs.active, apps.all)

    val state: Flow<NowPlaying?> = combine(live, input, apps, ::nowPlaying).distinctUntilChanged()
}

private fun nowPlaying(live: LiveValues, input: TvInput?, apps: List<TvApp>): NowPlaying? = when (live.app) {
    null -> null
    LAUNCHER -> NowPlaying.Home
    TV_APP -> input?.hdmi?.let(NowPlaying::Hdmi) ?: live.channel?.let(NowPlaying::Channel)
    else -> apps.find { it.intent.component.packageName == live.app && it.label.isNotBlank() }
        ?.let { NowPlaying.App(it.label) }
}
