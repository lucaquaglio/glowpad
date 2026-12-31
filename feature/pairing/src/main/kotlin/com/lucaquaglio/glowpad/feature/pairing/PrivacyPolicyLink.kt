package com.lucaquaglio.glowpad.feature.pairing

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import com.lucaquaglio.glowpad.core.designsystem.theme.GlowpadColors

internal const val PRIVACY_POLICY_URL = "https://github.com/lucaquaglio/glowpad/blob/main/docs/privacy-policy.md"

/** Google Play wants the policy linked inside the app too, also for someone who hasn't paired a TV. */
@Composable
internal fun PrivacyPolicyLink(modifier: Modifier = Modifier) {
    val browser = LocalUriHandler.current
    TextButton(
        onClick = {
            try {
                browser.openUri(PRIVACY_POLICY_URL)
            } catch (_: IllegalArgumentException) {
                // No browser on this phone: there's nothing to open the page with.
            }
        },
        modifier = modifier,
    ) {
        Text(
            text = stringResource(R.string.privacy_policy),
            style = MaterialTheme.typography.bodySmall,
            color = GlowpadColors.TextMuted,
        )
    }
}
