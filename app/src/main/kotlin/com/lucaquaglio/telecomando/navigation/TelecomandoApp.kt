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
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.lucaquaglio.telecomando.R
import com.lucaquaglio.telecomando.core.designsystem.component.AmbilightGlow
import com.lucaquaglio.telecomando.core.designsystem.component.TvPreview
import com.lucaquaglio.telecomando.feature.pairing.PairingScreen
import com.lucaquaglio.telecomando.feature.pairing.PinScreen
import com.lucaquaglio.telecomando.feature.pairing.navigation.PairingRoute
import com.lucaquaglio.telecomando.feature.pairing.navigation.PinRoute
import com.lucaquaglio.telecomando.feature.remote.navigation.RemoteRoute

/** Root composable: hosts the Navigation 3 back stack. Screens are plugged in by later work items. */
@Composable
fun TelecomandoApp(startRoute: NavKey, modifier: Modifier = Modifier) {
    val backStack = rememberNavBackStack(startRoute)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            modifier = Modifier.fillMaxSize().padding(padding),
            // Each screen gets its own ViewModelStore, cleared when the screen leaves the back stack.
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                entry<PairingRoute> {
                    PairingScreen(onContinue = { tv -> backStack.add(PinRoute(tv.host, tv.name)) })
                }
                entry<PinRoute> { route ->
                    PinScreen(
                        route = route,
                        onPaired = {
                            // Paired: the remote becomes the only screen, so Back leaves the app.
                            backStack.clear()
                            backStack.add(RemoteRoute)
                        },
                    )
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
