package com.lucaquaglio.telecomando.core.designsystem.icon

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Line icons from the mock, drawn on a 24x24 grid with round caps, tinted by the caller. */
object TelecomandoIcons {
    val Power: ImageVector by lazy { lineIcon("Power", 2f, "M12 3v8", "M6.3 7.3a8 8 0 1 0 11.4 0") }
    val Back: ImageVector by lazy { lineIcon("Back", 2f, "M9 14 4 9l5-5", "M4 9h11a5 5 0 0 1 0 10h-3") }
    val Home: ImageVector by lazy { lineIcon("Home", 2f, "M3 11 12 4l9 7", "M5 10v10h14V10") }
    val Menu: ImageVector by lazy {
        lineIcon(
            "Menu",
            2f,
            "M4 6h10M18 6h2M4 12h4M12 12h8M4 18h12",
            "M14 6a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
            "M8 12a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
            "M16 18a2 2 0 1 0 4 0a2 2 0 1 0 -4 0",
        )
    }
    val ChevronUp: ImageVector by lazy { lineIcon("ChevronUp", 2.2f, "m6 15 6-6 6 6") }
    val ChevronDown: ImageVector by lazy { lineIcon("ChevronDown", 2.2f, "m6 9 6 6 6-6") }
    val ChevronLeft: ImageVector by lazy { lineIcon("ChevronLeft", 2.2f, "m15 6-6 6 6 6") }
    val ChevronRight: ImageVector by lazy { lineIcon("ChevronRight", 2.2f, "m9 6 6 6-6 6") }
    val Microphone: ImageVector by lazy {
        lineIcon(
            "Microphone",
            2f,
            "M12 3a3 3 0 0 1 3 3v5a3 3 0 0 1 -6 0V6a3 3 0 0 1 3-3z",
            "M5 11a7 7 0 0 0 14 0M12 18v3",
        )
    }
    val Plus: ImageVector by lazy { lineIcon("Plus", 2f, "M12 5v14M5 12h14") }
    val Minus: ImageVector by lazy { lineIcon("Minus", 2f, "M5 12h14") }

    @Suppress("MaxLineLength") // SVG path data
    val Settings: ImageVector by lazy {
        lineIcon(
            "Settings",
            2f,
            "M12 9a3 3 0 1 0 0 6a3 3 0 1 0 0-6",
            "M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z",
        )
    }

    private fun lineIcon(name: String, strokeWidth: Float, vararg paths: String): ImageVector {
        val builder = ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        )
        paths.forEach { data ->
            builder.addPath(
                pathData = PathParser().parsePathString(data).toNodes(),
                stroke = SolidColor(androidx.compose.ui.graphics.Color.Black),
                strokeLineWidth = strokeWidth,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return builder.build()
    }
}
