package com.lucaquaglio.telecomando.feature.pairing

import androidx.compose.runtime.Composable
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.InfiniteAnimationPolicy
import androidx.compose.ui.platform.WindowRecomposerFactory
import androidx.compose.ui.platform.WindowRecomposerPolicy
import androidx.compose.ui.platform.createLifecycleAwareWindowRecomposer
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.awaitCancellation

/**
 * [captureRoboImage] with infinite animations, like an indeterminate progress spinner, held on
 * their first frame. Without this Robolectric keeps rendering spinner frames and a single
 * screenshot takes minutes on CI.
 */
@OptIn(InternalComposeUiApi::class)
internal fun captureStill(filePath: String, content: @Composable () -> Unit) {
    val factory = WindowRecomposerFactory { root -> root.createLifecycleAwareWindowRecomposer(HoldInfiniteAnimations) }
    WindowRecomposerPolicy.withFactory(factory) { captureRoboImage(filePath, content = content) }
}

private object HoldInfiniteAnimations : InfiniteAnimationPolicy {
    override suspend fun <R> onInfiniteOperation(block: suspend () -> R): R = awaitCancellation()
}
