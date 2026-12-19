package com.lucaquaglio.telecomando.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoColors

/**
 * The Ambilight halo around the mini TV. Directional modes light the left, right and top edges with different
 * colours (like the real 3-sided Ambilight); single-colour modes light all around.
 */
@Immutable
data class AmbilightGlow(
    val left: Color = Color.Transparent,
    val right: Color = Color.Transparent,
    val top: Color = Color.Transparent,
    val around: Color = Color.Transparent,
) {
    companion object {
        val None = AmbilightGlow()

        /** Follow video: warm left, cool right, violet top. [brightness] is 0..1. */
        fun followVideo(brightness: Float) = AmbilightGlow(
            left = TelecomandoColors.GlowOrange.copy(alpha = 0.85f * brightness),
            right = TelecomandoColors.GlowCyan.copy(alpha = 0.85f * brightness),
            top = TelecomandoColors.GlowViolet.copy(alpha = 0.8f * brightness),
        )

        /** Follow audio: magenta, blue and coral. */
        fun followAudio(brightness: Float) = AmbilightGlow(
            left = TelecomandoColors.GlowMagenta.copy(alpha = 0.85f * brightness),
            right = TelecomandoColors.GlowBlue.copy(alpha = 0.85f * brightness),
            top = TelecomandoColors.GlowCoral.copy(alpha = 0.7f * brightness),
        )

        /** One colour all around. */
        fun fixed(color: Color, brightness: Float) = AmbilightGlow(around = color.copy(alpha = 0.8f * brightness))

        /** Lounge light: soft warm amber, also shown while the TV screen is off. */
        fun lounge(brightness: Float) = AmbilightGlow(
            around = TelecomandoColors.GlowAmber.copy(
                alpha =
                0.75f * brightness,
            ),
        )
    }
}

/**
 * The signature element of the app: a small TV with its Ambilight halo, which fades between modes.
 */
@Composable
fun TvPreview(
    isOn: Boolean,
    glow: AmbilightGlow,
    modifier: Modifier = Modifier,
    label: String = "",
    width: Dp = 216.dp,
    height: Dp = 122.dp,
    content: (@Composable () -> Unit)? = null,
) {
    // Compose scales this by the system animator duration, so "Remove animations" turns it into a cut.
    val spec: AnimationSpec<Color> = tween(durationMillis = 500)
    val left by animateColorAsState(glow.left, spec, label = "glowLeft")
    val right by animateColorAsState(glow.right, spec, label = "glowRight")
    val top by animateColorAsState(glow.top, spec, label = "glowTop")
    val around by animateColorAsState(glow.around, spec, label = "glowAround")
    val shape = RoundedCornerShape(4.dp)
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width, height)
                .dropShadow(shape, Shadow(radius = 60.dp, color = around, spread = 12.dp))
                .dropShadow(shape, Shadow(radius = 46.dp, color = left, offset = DpOffset((-34).dp, 0.dp)))
                .dropShadow(shape, Shadow(radius = 46.dp, color = right, offset = DpOffset(34.dp, 0.dp)))
                .dropShadow(shape, Shadow(radius = 44.dp, color = top, offset = DpOffset(0.dp, (-26).dp)))
                .background(
                    brush = if (isOn) {
                        Brush.linearGradient(TelecomandoColors.ScreenGradient)
                    } else {
                        Brush.linearGradient(listOf(TelecomandoColors.ScreenOff, TelecomandoColors.ScreenOff))
                    },
                    shape = shape,
                )
                .padding(10.dp),
            contentAlignment = if (content != null) Alignment.Center else Alignment.BottomStart,
        ) {
            if (content != null) {
                content()
            } else if (isOn && label.isNotEmpty()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // Stand
        Box(Modifier.size(70.dp, 3.dp).background(TelecomandoColors.Outline, RoundedCornerShape(2.dp)))
    }
}
