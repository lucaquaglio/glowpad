package com.lucaquaglio.telecomando.core.testing

import androidx.activity.ComponentActivity
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.InfiniteAnimationPolicy
import androidx.compose.ui.platform.WindowRecomposerFactory
import androidx.compose.ui.platform.WindowRecomposerPolicy
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runAndroidComposeUiTest
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziATFAccessibilityCheckOptions
import com.github.takahirom.roborazzi.RoborazziATFAccessibilityChecker
import com.github.takahirom.roborazzi.RoborazziATFAccessibilityChecker.CheckLevel
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.checkRoboAccessibility
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckPreset
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoColors
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoTheme
import kotlinx.coroutines.awaitCancellation
import org.robolectric.RuntimeEnvironment

/**
 * Compares a screen with `src/test/screenshots/[name].png`, and in Italian with larger text with `[name]_it.png`:
 * Italian is longer, so what doesn't fit shows there first. Both must also pass the checks of Google's Accessibility
 * Scanner: labels, touch targets and contrast.
 */
fun snapScreen(name: String, content: @Composable () -> Unit) {
    val screen = @Composable {
        // A Surface like the app's Scaffold, so text gets the theme's content colour.
        TelecomandoTheme {
            Surface(color = TelecomandoColors.Ink, contentColor = TelecomandoColors.Text, content = content)
        }
    }
    captureStill("src/test/screenshots/$name.png", screen)
    checkAccessibility(screen)
    RuntimeEnvironment.setQualifiers("+it-rIT")
    RuntimeEnvironment.setFontScale(LARGER_TEXT)
    captureStill("src/test/screenshots/${name}_it.png", screen)
    checkAccessibility(screen)
}

private const val LARGER_TEXT = 1.3f

@OptIn(ExperimentalTestApi::class, ExperimentalRoborazziApi::class)
private fun checkAccessibility(screen: @Composable () -> Unit) = runAndroidComposeUiTest<ComponentActivity> {
    setContent(screen)
    onRoot().checkRoboAccessibility(
        RoborazziATFAccessibilityCheckOptions(
            checker = RoborazziATFAccessibilityChecker(preset = AccessibilityCheckPreset.LATEST),
            failureLevel = CheckLevel.Warning,
        ),
    )
}

/** Capturing waits until nothing moves, which an endless animation never allows. */
@OptIn(InternalComposeUiApi::class)
private fun captureStill(filePath: String, content: @Composable () -> Unit) {
    val factory = WindowRecomposerFactory { root -> root.createLifecycleAwareWindowRecomposer(HoldInfiniteAnimations) }
    WindowRecomposerPolicy.withFactory(factory) { captureRoboImage(filePath, content = content) }
}

private object HoldInfiniteAnimations : InfiniteAnimationPolicy {
    override suspend fun <R> onInfiniteOperation(block: suspend () -> R): R = awaitCancellation()
}
