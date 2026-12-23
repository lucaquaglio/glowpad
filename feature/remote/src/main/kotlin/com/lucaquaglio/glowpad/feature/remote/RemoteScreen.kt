package com.lucaquaglio.glowpad.feature.remote

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lucaquaglio.glowpad.core.data.connection.ConnectionState
import com.lucaquaglio.glowpad.core.data.remote.AppLaunch
import com.lucaquaglio.glowpad.core.data.remote.AppShortcut
import com.lucaquaglio.glowpad.core.data.remote.LiveValues
import com.lucaquaglio.glowpad.core.data.remote.NowPlaying
import com.lucaquaglio.glowpad.core.data.remote.WakeFailure
import com.lucaquaglio.glowpad.core.designsystem.component.AmbilightGlow
import com.lucaquaglio.glowpad.core.designsystem.component.DPad
import com.lucaquaglio.glowpad.core.designsystem.component.DPadLabels
import com.lucaquaglio.glowpad.core.designsystem.component.LabeledKey
import com.lucaquaglio.glowpad.core.designsystem.component.PrimaryButton
import com.lucaquaglio.glowpad.core.designsystem.component.RemoteKey
import com.lucaquaglio.glowpad.core.designsystem.component.RockerKey
import com.lucaquaglio.glowpad.core.designsystem.component.StatusDot
import com.lucaquaglio.glowpad.core.designsystem.component.TextKey
import com.lucaquaglio.glowpad.core.designsystem.component.TvPreview
import com.lucaquaglio.glowpad.core.designsystem.icon.GlowpadIcons
import com.lucaquaglio.glowpad.core.designsystem.theme.GlowpadColors
import com.lucaquaglio.glowpad.core.network.input.TvKey

/**
 * The remote, and the frame the other tabs share with it: when set, [otherTab] replaces the keys below the header and
 * the mini TV. It is told whether the TV can take commands. [tab] names the one shown.
 */
@Composable
fun RemoteScreen(
    onPairAgain: () -> Unit,
    onTvs: () -> Unit,
    glow: AmbilightGlow,
    accent: Color,
    modifier: Modifier = Modifier,
    tab: String = "",
    otherTab: (@Composable (enabled: Boolean) -> Unit)? = null,
    viewModel: RemoteViewModel = hiltViewModel(),
) {
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val live by viewModel.live.collectAsStateWithLifecycle()
    val nowPlaying by viewModel.nowPlaying.collectAsStateWithLifecycle()
    val switchingPower by viewModel.switchingPower.collectAsStateWithLifecycle()
    val turningOn by viewModel.turningOn.collectAsStateWithLifecycle()
    val wakeFailure by viewModel.wakeFailure.collectAsStateWithLifecycle()
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(viewModel, haptics) {
        viewModel.failures.collect { haptics.performHapticFeedback(HapticFeedbackType.Reject) }
    }
    val network = rememberLocalNetworkPermission()
    HardwareVolumeKeys(enabled = network.granted && connection is ConnectionState.Connected) { key, held ->
        if (held) viewModel.repeat(key) else viewModel.press(key)
    }
    RemoteContent(
        connection = connection,
        feedback = feedback,
        live = live,
        nowPlaying = nowPlaying,
        onKey = viewModel::press,
        onApp = viewModel::open,
        onPower = viewModel::togglePower,
        switchingPower = switchingPower,
        turningOn = turningOn,
        wakeFailure = wakeFailure,
        onPairAgain = onPairAgain,
        onTvs = onTvs,
        hasNetworkPermission = network.granted,
        onRequestPermission = network.request,
        glow = glow,
        accent = accent,
        tab = tab,
        otherTab = otherTab,
        modifier = modifier,
    )
}

/** The remote screen: header, mini TV, the last tap's outcome, the keys, and app shortcuts. */
@Composable
fun RemoteContent(
    connection: ConnectionState,
    feedback: RemoteFeedback?,
    onKey: (TvKey) -> Unit,
    onApp: (AppShortcut) -> Unit,
    onPower: () -> Unit,
    onPairAgain: () -> Unit,
    modifier: Modifier = Modifier,
    onTvs: () -> Unit = {},
    live: LiveValues = LiveValues(),
    nowPlaying: NowPlaying? = null,
    switchingPower: Boolean = false,
    turningOn: Boolean = false,
    wakeFailure: WakeFailure.Reason? = null,
    hasNetworkPermission: Boolean = true,
    onRequestPermission: () -> Unit = {},
    glow: AmbilightGlow = AmbilightGlow.None,
    accent: Color = GlowpadColors.GlowOrange,
    tab: String = "",
    otherTab: (@Composable (enabled: Boolean) -> Unit)? = null,
) {
    val awake = connection is ConnectionState.Connected
    val haptics = LocalHapticFeedback.current
    // A light tick on every tap, like a real key; RemoteScreen adds a distinct buzz when the TV didn't get it.
    val press: (TvKey) -> Unit = { key ->
        haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
        onKey(key)
    }
    val power = {
        haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
        onPower()
    }
    // Each tab starts at the top instead of sharing one scroll position.
    val scroll = rememberSaveable(tab, saver = ScrollState.Saver) { ScrollState(0) }
    Column(
        modifier = modifier
            .fillMaxSize()
            // The tab bar below takes care of the bottom edge.
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .verticalScroll(scroll)
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            RemoteHeader(connection, Modifier.weight(1f), turningOn, blocked = !hasNetworkPermission)
            RemoteKey(onClick = onTvs, modifier = Modifier.size(48.dp), shape = CircleShape) {
                Icon(
                    imageVector = GlowpadIcons.Settings,
                    contentDescription = stringResource(R.string.remote_tvs),
                    modifier = Modifier.size(22.dp),
                )
            }
            PowerButton(
                connection = connection,
                switching = switchingPower,
                reachable = hasNetworkPermission,
                onClick = power,
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            TvPreview(
                isOn = awake,
                glow = if (awake) glow else AmbilightGlow.None,
                label = nowPlaying.label(),
            )
            FeedbackLine(feedback)
        }
        when {
            !hasNetworkPermission -> Prompt(
                body = stringResource(R.string.remote_permission_body),
                action = stringResource(R.string.remote_permission_allow),
                onAction = onRequestPermission,
            )
            connection is ConnectionState.Unauthorized -> Prompt(
                body = stringResource(R.string.remote_repair_body),
                action = stringResource(R.string.remote_repair),
                onAction = onPairAgain,
            )
            connection is ConnectionState.CertificateChanged -> Prompt(
                body = stringResource(R.string.remote_certificate_body),
                action = stringResource(R.string.remote_repair),
                onAction = onPairAgain,
            )
            else -> {
                val turnOn = TurnOn(turningOn, enabled = !switchingPower, onClick = power)
                when (connection) {
                    is ConnectionState.Standby -> TurnOnPrompt(stringResource(R.string.remote_standby_body), turnOn)
                    is ConnectionState.Offline ->
                        OfflinePrompt(connection.tv, wakeFailure, turnOn, onFind = onPairAgain)
                    else -> Unit
                }
                if (otherTab != null) {
                    otherTab(awake)
                } else {
                    NavigationKeys(enabled = awake, accent = accent, onKey = press)
                    VolumeAndChannelKeys(live, enabled = awake, onKey = press)
                    AppShortcuts(enabled = awake) { app ->
                        haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                        onApp(app)
                    }
                }
            }
        }
    }
}

/** What's wrong and the one thing that fixes it. */
@Composable
private fun Prompt(body: String, action: String, onAction: () -> Unit) {
    Text(body, style = MaterialTheme.typography.bodyMedium, color = GlowpadColors.TextMuted)
    PrimaryButton(action, onAction)
}

@Composable
private fun NavigationKeys(enabled: Boolean, accent: Color, onKey: (TvKey) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val keys = listOf(
                Triple(TvKey.Back, R.string.remote_key_back, GlowpadIcons.Back),
                Triple(TvKey.Home, R.string.remote_key_home, GlowpadIcons.Home),
                Triple(TvKey.Menu, R.string.remote_key_menu, GlowpadIcons.Menu),
            )
            keys.forEach { (key, label, icon) ->
                LabeledKey(
                    label = stringResource(label),
                    icon = icon,
                    onClick = { onKey(key) },
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        DPad(
            onUp = { onKey(TvKey.Up) },
            onDown = { onKey(TvKey.Down) },
            onLeft = { onKey(TvKey.Left) },
            onRight = { onKey(TvKey.Right) },
            onOk = { onKey(TvKey.Ok) },
            okColor = accent,
            enabled = enabled,
            labels = DPadLabels(
                up = stringResource(R.string.remote_key_up),
                down = stringResource(R.string.remote_key_down),
                left = stringResource(R.string.remote_key_left),
                right = stringResource(R.string.remote_key_right),
                ok = stringResource(R.string.remote_key_ok),
            ),
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

/** Volume on the left and channels on the right, each with the TV's own value, and mute in between. */
@Composable
private fun VolumeAndChannelKeys(live: LiveValues, enabled: Boolean, onKey: (TvKey) -> Unit) {
    val volume = live.volume
    val muted = volume?.muted == true
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RockerKey(
            value = when {
                volume == null -> stringResource(R.string.remote_volume)
                muted -> stringResource(R.string.remote_volume_muted)
                else -> stringResource(R.string.remote_volume_value, volume.current)
            },
            upIcon = GlowpadIcons.Plus,
            upLabel = stringResource(R.string.remote_key_volume_up),
            onUp = { onKey(TvKey.VolumeUp) },
            downIcon = GlowpadIcons.Minus,
            downLabel = stringResource(R.string.remote_key_volume_down),
            onDown = { onKey(TvKey.VolumeDown) },
            enabled = enabled,
        )
        TextKey(
            label = stringResource(if (muted) R.string.remote_unmute else R.string.remote_key_mute),
            onClick = { onKey(TvKey.Mute) },
            enabled = enabled,
            containerColor = if (muted) GlowpadColors.SurfaceSelected else GlowpadColors.Surface,
            modifier = Modifier.weight(1f).height(59.dp),
        )
        RockerKey(
            value = live.channel?.let { stringResource(R.string.remote_channel_value, it.preset) }
                ?: stringResource(R.string.remote_channel),
            upIcon = GlowpadIcons.ChevronUp,
            upLabel = stringResource(R.string.remote_key_channel_up),
            onUp = { onKey(TvKey.ChannelUp) },
            downIcon = GlowpadIcons.ChevronDown,
            downLabel = stringResource(R.string.remote_key_channel_down),
            onDown = { onKey(TvKey.ChannelDown) },
            enabled = enabled,
        )
    }
}

/** "Sent: Back" under the TV, or why it wasn't; announced to TalkBack only when a tap fails. */
@Composable
private fun FeedbackLine(feedback: RemoteFeedback?) {
    val label = when (feedback) {
        null -> ""
        is KeyFeedback -> stringResource(feedback.key.label())
        is AppFeedback -> stringResource(feedback.app.label())
    }
    val text = when {
        feedback == null -> ""
        feedback.sent -> stringResource(R.string.remote_feedback_sent, label)
        feedback is AppFeedback && feedback.result == AppLaunch.NotInstalled ->
            stringResource(R.string.remote_feedback_not_installed, label)
        else -> stringResource(R.string.remote_feedback_failed, label)
    }
    // A new node per press: TalkBack announces a second failure of the same key even though the text is the same.
    key(feedback?.id) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (feedback?.sent == false) MaterialTheme.colorScheme.error else GlowpadColors.TextMuted,
            modifier = Modifier
                .heightIn(min = 18.dp)
                .testTag("feedback")
                .semantics { if (feedback?.sent == false) liveRegion = LiveRegionMode.Polite },
        )
    }
}

@Composable
private fun NowPlaying?.label(): String = when (this) {
    null -> ""
    is NowPlaying.App -> label
    is NowPlaying.Channel ->
        channel.name.ifBlank { stringResource(R.string.remote_channel_value, channel.preset) }
    is NowPlaying.Hdmi -> stringResource(R.string.remote_now_hdmi, number)
    NowPlaying.Home -> stringResource(R.string.remote_now_home)
}

@StringRes
private fun TvKey.label(): Int = keyLabels.getValue(this)

private val keyLabels = mapOf(
    TvKey.Back to R.string.remote_key_back,
    TvKey.Home to R.string.remote_key_home,
    TvKey.Menu to R.string.remote_key_menu,
    TvKey.Up to R.string.remote_key_up,
    TvKey.Down to R.string.remote_key_down,
    TvKey.Left to R.string.remote_key_left,
    TvKey.Right to R.string.remote_key_right,
    TvKey.Ok to R.string.remote_key_ok,
    TvKey.VolumeUp to R.string.remote_key_volume_up,
    TvKey.VolumeDown to R.string.remote_key_volume_down,
    TvKey.Mute to R.string.remote_key_mute,
    TvKey.ChannelUp to R.string.remote_key_channel_up,
    TvKey.ChannelDown to R.string.remote_key_channel_down,
    TvKey.Source to R.string.remote_key_source,
    TvKey.Standby to R.string.remote_key_standby,
)

@Composable
fun RemoteHeader(
    connection: ConnectionState,
    modifier: Modifier = Modifier,
    turningOn: Boolean = false,
    blocked: Boolean = false,
) {
    val tv = connection.tv
    val (label, color) = connection.status(turningOn, blocked)
    val dot by animateColorAsState(color, label = "statusDot")
    val name = tv?.name.orEmpty()
    val description = stringResource(R.string.remote_status_description, name, label)
    Column(
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            // Announced when it changes, e.g. when the TV goes to standby.
            modifier = Modifier
                .testTag("status")
                .clearAndSetSemantics {
                    contentDescription = description
                    liveRegion = LiveRegionMode.Polite
                },
        ) {
            StatusDot(dot)
            Text(label, style = MaterialTheme.typography.bodyMedium, color = GlowpadColors.TextMuted)
        }
    }
}

@Composable
private fun ConnectionState.status(turningOn: Boolean, blocked: Boolean): Pair<String, Color> = when (this) {
    ConnectionState.NoTv, is ConnectionState.Connecting ->
        stringResource(R.string.remote_status_connecting) to GlowpadColors.Standby
    is ConnectionState.Connected -> stringResource(R.string.remote_status_connected) to GlowpadColors.Connected
    is ConnectionState.Standby -> stringResource(
        if (turningOn) R.string.remote_status_turning_on else R.string.remote_status_standby,
    ) to GlowpadColors.Accent
    is ConnectionState.Offline -> stringResource(
        when {
            // Without the network permission, silence says nothing about the TV.
            blocked -> R.string.remote_status_unreachable
            turningOn -> R.string.remote_status_turning_on
            else -> R.string.remote_status_offline
        },
    ) to GlowpadColors.Standby
    is ConnectionState.Unauthorized ->
        stringResource(R.string.remote_status_unauthorized) to MaterialTheme.colorScheme.error
    is ConnectionState.CertificateChanged ->
        stringResource(R.string.remote_status_certificate) to MaterialTheme.colorScheme.error
}
