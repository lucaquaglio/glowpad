package com.lucaquaglio.telecomando.navigation

import androidx.compose.foundation.layout.Box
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
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.lucaquaglio.telecomando.R
import com.lucaquaglio.telecomando.feature.remote.navigation.RemoteRoute

/** Root composable: hosts the Navigation 3 back stack. Screens are plugged in by later work items. */
@Composable
fun TelecomandoApp(modifier: Modifier = Modifier) {
    val backStack = rememberNavBackStack(RemoteRoute)
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLastOrNull() },
            modifier = Modifier.fillMaxSize().padding(padding),
            entryProvider = entryProvider {
                entry<RemoteRoute> {
                    Box(
                        modifier = Modifier.fillMaxSize().testTag("placeholder"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            },
        )
    }
}
