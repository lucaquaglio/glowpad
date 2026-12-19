package com.lucaquaglio.telecomando.feature.remote

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.lucaquaglio.telecomando.core.data.remote.AppShortcut
import com.lucaquaglio.telecomando.core.designsystem.component.PillButton
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoColors

/** One tap opens the app on the TV. */
@Composable
internal fun AppShortcuts(enabled: Boolean, onApp: (AppShortcut) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AppShortcut.entries.forEach { app ->
            val (container, content) = app.colors()
            PillButton(
                text = stringResource(app.label()),
                containerColor = container,
                contentColor = content,
                onClick = { onApp(app) },
                enabled = enabled,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private fun AppShortcut.colors(): Pair<Color, Color> = when (this) {
    AppShortcut.Netflix -> TelecomandoColors.Netflix to TelecomandoColors.BrandLabel
    AppShortcut.YouTube -> TelecomandoColors.YouTube to TelecomandoColors.BrandLabel
    AppShortcut.PrimeVideo -> TelecomandoColors.PrimeVideo to TelecomandoColors.PrimeVideoText
}

@StringRes
internal fun AppShortcut.label(): Int = when (this) {
    AppShortcut.Netflix -> R.string.remote_app_netflix
    AppShortcut.YouTube -> R.string.remote_app_youtube
    AppShortcut.PrimeVideo -> R.string.remote_app_prime_video
}
