package com.lucaquaglio.telecomando.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoColors

/**
 * A card that can be picked from a list: TVs on the pairing screen, Ambilight modes and inputs. The selected one gets
 * a 2 dp border in [accent].
 */
@Composable
fun SelectableTile(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = TelecomandoColors.GlowOrange,
    containerColor: Color = TelecomandoColors.Surface,
    horizontalPadding: Dp = 16.dp,
    contentAlignment: Alignment = Alignment.CenterStart,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) accent else TelecomandoColors.Outline,
                shape = shape,
            )
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = horizontalPadding),
        contentAlignment = contentAlignment,
    ) {
        CompositionLocalProvider(LocalContentColor provides TelecomandoColors.Text) { content() }
    }
}
