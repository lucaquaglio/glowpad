package com.lucaquaglio.telecomando.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lucaquaglio.telecomando.core.designsystem.icon.TelecomandoIcons
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoColors

/** Accessibility labels for the D-pad, passed in so callers can localise them. */
data class DPadLabels(
    val up: String = "Up",
    val down: String = "Down",
    val left: String = "Left",
    val right: String = "Right",
    val ok: String = "OK",
)

/**
 * The round D-pad from the mock: four 48 dp arrow targets on a 196 dp disc, with an OK button in the middle whose
 * colour follows the Ambilight mode.
 */
@Composable
fun DPad(
    onUp: () -> Unit,
    onDown: () -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onOk: () -> Unit,
    modifier: Modifier = Modifier,
    okColor: Color = TelecomandoColors.GlowOrange,
    enabled: Boolean = true,
    labels: DPadLabels = DPadLabels(),
) {
    Box(
        modifier = modifier
            .size(196.dp)
            .clip(CircleShape)
            .background(TelecomandoColors.Surface)
            .border(1.dp, TelecomandoColors.Outline, CircleShape),
    ) {
        Arrow(TelecomandoIcons.ChevronUp, labels.up, onUp, enabled, Alignment.TopCenter, 0.dp, 4.dp)
        Arrow(TelecomandoIcons.ChevronDown, labels.down, onDown, enabled, Alignment.BottomCenter, 0.dp, (-4).dp)
        Arrow(TelecomandoIcons.ChevronLeft, labels.left, onLeft, enabled, Alignment.CenterStart, 4.dp, 0.dp)
        Arrow(TelecomandoIcons.ChevronRight, labels.right, onRight, enabled, Alignment.CenterEnd, (-4).dp, 0.dp)
        RemoteKey(
            onClick = onOk,
            enabled = enabled,
            shape = CircleShape,
            containerColor = if (enabled) okColor else TelecomandoColors.SurfacePressed,
            borderColor = Color.Transparent,
            modifier = Modifier.align(Alignment.Center).size(84.dp),
        ) {
            val color = if (enabled) TelecomandoColors.Ink else TelecomandoColors.TextMuted
            Text(labels.ok, style = MaterialTheme.typography.labelLarge.copy(color = color))
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.Arrow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean,
    alignment: Alignment,
    dx: Dp,
    dy: Dp,
) {
    RemoteKey(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        containerColor = Color.Transparent,
        borderColor = Color.Transparent,
        modifier = Modifier
            .align(alignment)
            .offset(dx, dy)
            .size(48.dp)
            .semantics { contentDescription = label },
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = TelecomandoColors.Text)
    }
}
