package com.lucaquaglio.telecomando.feature.sources

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lucaquaglio.telecomando.core.designsystem.component.SelectableTile

private const val COLUMNS = 3

/** Every app on the TV, with the one in front highlighted. Nothing until the TV has listed them. */
@Composable
internal fun AppsGrid(apps: List<SourceApp>, enabled: Boolean, accent: Color, onApp: (SourceApp) -> Unit) {
    if (apps.isEmpty()) return
    Text(
        text = stringResource(R.string.sources_apps),
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.semantics { heading() },
    )
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        apps.chunked(COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { app ->
                    SelectableTile(
                        selected = enabled && app.active,
                        onClick = { onApp(app) },
                        enabled = enabled,
                        accent = accent,
                        horizontalPadding = 8.dp,
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.weight(1f).heightIn(min = 64.dp),
                    ) {
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                // The last row keeps the columns of the others.
                repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
