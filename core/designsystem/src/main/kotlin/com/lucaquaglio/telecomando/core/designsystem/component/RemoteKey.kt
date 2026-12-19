package com.lucaquaglio.telecomando.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoColors

private const val PRESSED_SCALE = 0.96f
private const val PRESSED_DARKEN = 0.15f

/**
 * The basic remote key: a dark rounded surface with a hairline border that darkens and shrinks slightly while
 * pressed, like the mock's `.k` class.
 */
@Composable
fun RemoteKey(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(16.dp),
    containerColor: Color = TelecomandoColors.Surface,
    borderColor: Color = TelecomandoColors.Outline,
    onClickLabel: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (pressed) PRESSED_SCALE else 1f, label = "keyScale")
    // Neutral keys use the mock's pressed surface; coloured keys (OK, apps) darken their own colour so the label
    // keeps its contrast.
    val pressedColor = when (containerColor) {
        TelecomandoColors.Surface, Color.Transparent -> TelecomandoColors.SurfacePressed
        else -> lerp(containerColor, Color.Black, PRESSED_DARKEN)
    }
    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(if (pressed) pressedColor else containerColor)
            // Keyboard and D-pad users see a light ring on the focused key.
            .border(if (focused) 2.dp else 1.dp, if (focused) TelecomandoColors.Text else borderColor, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClickLabel = onClickLabel,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides TelecomandoColors.Text) { content() }
    }
}

/** A remote key with an icon and a text label, e.g. Back, Home and Menu. */
@Composable
fun LabeledKey(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    RemoteKey(onClick = onClick, modifier = modifier.height(48.dp), enabled = enabled) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = TelecomandoColors.Text)
            Text(label, style = MaterialTheme.typography.labelMedium, color = TelecomandoColors.Text)
        }
    }
}

/** A remote key that only shows text, e.g. Mute and Source. */
@Composable
fun TextKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = TelecomandoColors.Surface,
    icon: ImageVector? = null,
) {
    RemoteKey(onClick = onClick, modifier = modifier, enabled = enabled, containerColor = containerColor) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = TelecomandoColors.Text)
            }
            Text(label, style = MaterialTheme.typography.labelMedium, color = TelecomandoColors.Text)
        }
    }
}
