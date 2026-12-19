package com.lucaquaglio.telecomando.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.lucaquaglio.telecomando.R
import com.lucaquaglio.telecomando.core.designsystem.component.AmbilightGlow
import com.lucaquaglio.telecomando.core.designsystem.component.TvPreview
import com.lucaquaglio.telecomando.feature.pairing.PairingScreen
import com.lucaquaglio.telecomando.feature.pairing.navigation.PairingRoute
import com.lucaquaglio.telecomando.feature.remote.navigation.RemoteRoute

/** Root composable: hosts the Navigation 3 back stack. Screens are plugged in by later work items. */
@Composable
fun TelecomandoApp(modifier: Modifier = Modifier) {
    val backStack = rememberNavBackStack(PairingRoute)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            modifier = Modifier.fillMaxSize().padding(padding),
            entryProvider = entryProvider {
                entry<PairingRoute> {
                    PairingScreen(onContinue = { backStack.add(RemoteRoute) })
                }
                entry<RemoteRoute> {
                    Column(
                        modifier = Modifier.fillMaxSize().testTag("placeholder"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterVertically),
                    ) {
                        TvPreview(isOn = true, glow = AmbilightGlow.followVideo(brightness = 0.7f))
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            },
        )
    }
}
