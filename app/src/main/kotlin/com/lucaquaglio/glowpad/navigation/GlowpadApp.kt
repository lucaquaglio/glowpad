package com.lucaquaglio.glowpad.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.lucaquaglio.glowpad.feature.install.InstallScreen
import com.lucaquaglio.glowpad.feature.install.navigation.InstallRoute
import com.lucaquaglio.glowpad.feature.pairing.PairingScreen
import com.lucaquaglio.glowpad.feature.pairing.PinScreen
import com.lucaquaglio.glowpad.feature.pairing.TvsScreen
import com.lucaquaglio.glowpad.feature.pairing.navigation.PairingRoute
import com.lucaquaglio.glowpad.feature.pairing.navigation.PinRoute
import com.lucaquaglio.glowpad.feature.pairing.navigation.TvsRoute
import com.lucaquaglio.glowpad.feature.remote.navigation.RemoteRoute

/** Root composable: hosts the Navigation 3 back stack. Screens are plugged in by later work items. */
@Composable
fun GlowpadApp(startRoute: NavKey, modifier: Modifier = Modifier) {
    val backStack = rememberNavBackStack(startRoute)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        // Each screen pads itself for the system bars.
        contentWindowInsets = WindowInsets(0),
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
                    MainTabs(
                        onPairAgain = {
                            backStack.clear()
                            backStack.add(PairingRoute)
                        },
                        onTvs = { backStack.add(TvsRoute) },
                        onInstall = { backStack.add(InstallRoute) },
                    )
                }
                entry<InstallRoute> { InstallScreen() }
                entry<TvsRoute> {
                    TvsScreen(
                        onAdd = { backStack.add(PairingRoute) },
                        onPairAgain = { tv -> backStack.add(PinRoute(tv.host, tv.name)) },
                        onNoneLeft = {
                            backStack.clear()
                            backStack.add(PairingRoute)
                        },
                    )
                }
            },
        )
    }
}
