package com.lucaquaglio.telecomando.feature.remote

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.lucaquaglio.telecomando.core.data.connection.ConnectionState
import com.lucaquaglio.telecomando.core.designsystem.component.AmbilightGlow
import com.lucaquaglio.telecomando.core.designsystem.component.PrimaryButton
import com.lucaquaglio.telecomando.core.designsystem.component.StatusDot
import com.lucaquaglio.telecomando.core.designsystem.component.TvPreview
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoColors
import com.lucaquaglio.telecomando.core.model.PairedTv

@Composable
fun RemoteScreen(onPairAgain: () -> Unit, viewModel: RemoteViewModel = hiltViewModel()) {
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    RemoteContent(connection = connection, onPairAgain = onPairAgain)
}

/** The remote screen; for now the header and the mini TV. Keys arrive with WI-09. */
@Composable
fun RemoteContent(connection: ConnectionState, onPairAgain: () -> Unit, modifier: Modifier = Modifier) {
    val awake = connection is ConnectionState.Connected
    Column(
        modifier = modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(26.dp),
    ) {
        RemoteHeader(connection)
        TvPreview(
            isOn = awake,
            glow = if (awake) AmbilightGlow.followVideo(brightness = 0.7f) else AmbilightGlow.None,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        if (connection is ConnectionState.Unauthorized || connection is ConnectionState.CertificateChanged) {
            Text(
                stringResource(R.string.remote_repair_body),
                style = MaterialTheme.typography.bodyMedium,
                color = TelecomandoColors.TextMuted,
            )
            PrimaryButton(stringResource(R.string.remote_repair), onPairAgain)
        }
    }
}

@Composable
fun RemoteHeader(connection: ConnectionState, modifier: Modifier = Modifier) {
    val tv = connection.tv
    val (label, color) = connection.status()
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
            Text(label, style = MaterialTheme.typography.bodyMedium, color = TelecomandoColors.TextMuted)
        }
    }
}

private val ConnectionState.tv: PairedTv?
    get() = when (this) {
        ConnectionState.NoTv -> null
        is ConnectionState.Connecting -> tv
        is ConnectionState.Connected -> tv
        is ConnectionState.Standby -> tv
        is ConnectionState.Offline -> tv
        is ConnectionState.Unauthorized -> tv
        is ConnectionState.CertificateChanged -> tv
    }

@Composable
private fun ConnectionState.status(): Pair<String, Color> = when (this) {
    ConnectionState.NoTv, is ConnectionState.Connecting ->
        stringResource(R.string.remote_status_connecting) to TelecomandoColors.Standby
    is ConnectionState.Connected -> stringResource(R.string.remote_status_connected) to TelecomandoColors.Connected
    is ConnectionState.Standby -> stringResource(R.string.remote_status_standby) to TelecomandoColors.Accent
    is ConnectionState.Offline -> stringResource(R.string.remote_status_offline) to TelecomandoColors.Standby
    is ConnectionState.Unauthorized ->
        stringResource(R.string.remote_status_unauthorized) to MaterialTheme.colorScheme.error
    is ConnectionState.CertificateChanged ->
        stringResource(R.string.remote_status_certificate) to MaterialTheme.colorScheme.error
}
