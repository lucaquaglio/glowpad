package com.lucaquaglio.glowpad.navigation

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lucaquaglio.glowpad.core.designsystem.component.GlowpadTabBar
import com.lucaquaglio.glowpad.feature.ambilight.AmbilightControls
import com.lucaquaglio.glowpad.feature.ambilight.AmbilightViewModel
import com.lucaquaglio.glowpad.feature.ambilight.R as AmbilightR
import com.lucaquaglio.glowpad.feature.ambilight.accent
import com.lucaquaglio.glowpad.feature.ambilight.glow
import com.lucaquaglio.glowpad.feature.remote.R as RemoteR
import com.lucaquaglio.glowpad.feature.remote.RemoteScreen
import com.lucaquaglio.glowpad.feature.sources.R as SourcesR
import com.lucaquaglio.glowpad.feature.sources.SourcesControls
import com.lucaquaglio.glowpad.feature.sources.SourcesViewModel

private enum class MainTab(@param:StringRes val title: Int) {
    Remote(RemoteR.string.remote_tab),
    Ambilight(AmbilightR.string.ambilight_tab),
    Sources(SourcesR.string.sources_tab),
}

/**
 * The app once a TV is paired: header and mini TV stay put while the tabs change what's below. Ambilight is read on
 * every tab, because the mini TV's halo and the accent color follow it.
 */
@Composable
internal fun MainTabs(
    onPairAgain: () -> Unit,
    onTvs: () -> Unit,
    onInstall: (() -> Unit)?,
    ambilight: AmbilightViewModel = hiltViewModel(),
    sources: SourcesViewModel = hiltViewModel(),
) {
    var tab by rememberSaveable { mutableStateOf(MainTab.Remote) }
    val state by ambilight.state.collectAsStateWithLifecycle()
    // Followed on every tab: the TV moving to another app is the only sign that the picked input is gone.
    val inputs by sources.state.collectAsStateWithLifecycle()
    BackHandler(enabled = tab != MainTab.Remote) { tab = MainTab.Remote }
    Column(Modifier.fillMaxSize()) {
        RemoteScreen(
            onPairAgain = onPairAgain,
            onTvs = onTvs,
            modifier = Modifier.weight(1f),
            glow = state.glow,
            accent = state.accent,
            tab = tab.name,
            otherTab = when (tab) {
                MainTab.Remote -> null
                MainTab.Ambilight -> { enabled -> AmbilightControls(state, enabled, ambilight) }
                MainTab.Sources -> { enabled -> SourcesControls(inputs, enabled, state.accent, onInstall, sources) }
            },
        )
        GlowpadTabBar(
            tabs = MainTab.entries.map { stringResource(it.title) },
            selectedIndex = tab.ordinal,
            onSelect = { tab = MainTab.entries[it] },
            accent = state.accent,
        )
    }
}
