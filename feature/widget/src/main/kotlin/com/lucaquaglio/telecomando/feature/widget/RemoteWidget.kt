package com.lucaquaglio.telecomando.feature.widget

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoColors
import com.lucaquaglio.telecomando.core.model.PairedTv
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first

private val COMMAND = ActionParameters.Key<String>("command")

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface WidgetEntryPoint {
    fun commands(): WidgetCommands
}

private fun commands(context: Context): WidgetCommands =
    EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java).commands()

class RemoteWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RemoteWidget()
}

/** Power, volume and Ambilight on the home screen, always dark like the app. */
internal class RemoteWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val commands = commands(context)
        val firstTv = commands.tv.first()
        provideContent {
            val tv by commands.tv.collectAsState(firstTv)
            val status by commands.status.collectAsState()
            WidgetContent(tv, status?.takeIf { it.isAbout(tv) })
        }
    }
}

internal class CommandAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val command = QuickCommand.entries.find { it.name == parameters[COMMAND] } ?: return
        commands(context).run(command)
    }
}

@Composable
private fun WidgetContent(tv: PairedTv?, status: WidgetStatus?) {
    val context = LocalContext.current
    val openApp = context.packageManager.getLaunchIntentForPackage(context.packageName)
    Column(
        modifier = GlanceModifier.fillMaxSize().background(TelecomandoColors.Ink).cornerRadius(24.dp).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val header = GlanceModifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
        Column(if (openApp == null) header else header.clickable(actionStartActivity(openApp))) {
            Text(
                text = tv?.name ?: context.getString(R.string.widget_name),
                maxLines = 1,
                style = TextStyle(ColorProvider(TelecomandoColors.Text), 16.sp, FontWeight.Medium),
            )
            Text(
                text = when {
                    tv == null -> context.getString(R.string.widget_no_tv)
                    status == null -> ""
                    status.number == null -> context.getString(status.text)
                    else -> context.getString(status.text, status.number)
                },
                maxLines = 1,
                style = TextStyle(ColorProvider(TelecomandoColors.TextMuted), 13.sp),
            )
        }
        if (tv != null) Keys()
    }
}

@Composable
private fun Keys() {
    Row(GlanceModifier.fillMaxWidth().padding(top = 4.dp)) {
        Key(QuickCommand.Power, R.drawable.widget_power, R.string.widget_power, GlanceModifier.defaultWeight())
        Key(
            QuickCommand.VolumeDown,
            R.drawable.widget_volume_down,
            R.string.widget_volume_down,
            GlanceModifier.defaultWeight(),
        )
        Key(
            QuickCommand.VolumeUp,
            R.drawable.widget_volume_up,
            R.string.widget_volume_up,
            GlanceModifier.defaultWeight(),
        )
        Key(
            QuickCommand.Ambilight,
            R.drawable.widget_ambilight,
            R.string.widget_ambilight,
            GlanceModifier.defaultWeight(),
        )
    }
}

@Composable
private fun Key(command: QuickCommand, @DrawableRes icon: Int, @StringRes label: Int, modifier: GlanceModifier) {
    val description = LocalContext.current.getString(label)
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = GlanceModifier
                .size(48.dp)
                .cornerRadius(24.dp)
                .background(TelecomandoColors.Surface)
                .clickable(actionRunCallback<CommandAction>(actionParametersOf(COMMAND to command.name)))
                .semantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                provider = ImageProvider(icon),
                contentDescription = null,
                modifier = GlanceModifier.size(24.dp),
                colorFilter = ColorFilter.tint(ColorProvider(TelecomandoColors.Text)),
            )
        }
    }
}
