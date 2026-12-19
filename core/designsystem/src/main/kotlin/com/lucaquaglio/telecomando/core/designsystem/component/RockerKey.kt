package com.lucaquaglio.telecomando.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoColors

/**
 * A tall two-way key with a value in the middle, used for volume (+/−) and channels (up/down).
 */
@Composable
fun RockerKey(
    value: String,
    upIcon: ImageVector,
    upLabel: String,
    onUp: () -> Unit,
    downIcon: ImageVector,
    downLabel: String,
    onDown: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .width(64.dp)
            .height(128.dp)
            .clip(shape)
            .background(TelecomandoColors.Surface)
            .border(1.dp, TelecomandoColors.Outline, shape),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        RockerHalf(upIcon, upLabel, onUp, enabled)
        Text(value, style = MaterialTheme.typography.bodySmall, color = TelecomandoColors.TextMuted)
        RockerHalf(downIcon, downLabel, onDown, enabled)
    }
}

@Composable
private fun RockerHalf(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean) {
    RemoteKey(
        onClick = onClick,
        enabled = enabled,
        containerColor = Color.Transparent,
        borderColor = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .semantics { contentDescription = label },
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = TelecomandoColors.Text)
    }
}
