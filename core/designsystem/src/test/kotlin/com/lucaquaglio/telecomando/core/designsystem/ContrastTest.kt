package com.lucaquaglio.telecomando.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.lucaquaglio.telecomando.core.designsystem.theme.TelecomandoColors
import org.junit.Assert.assertTrue
import org.junit.Test

/** WCAG 2.1 AA: normal text needs at least 4.5:1 against its background. */
class ContrastTest {
    private fun contrast(a: Color, b: Color): Float {
        val l1 = maxOf(a.luminance(), b.luminance())
        val l2 = minOf(a.luminance(), b.luminance())
        return (l1 + 0.05f) / (l2 + 0.05f)
    }

    private fun assertAa(text: Color, background: Color, name: String) {
        val ratio = contrast(text, background)
        assertTrue("$name contrast is $ratio, needs 4.5", ratio >= 4.5f)
    }

    @Test
    fun lightTextPassesOnEveryBackground() {
        val backgrounds = mapOf(
            "ink" to TelecomandoColors.Ink,
            "surface" to TelecomandoColors.Surface,
            "pressed" to TelecomandoColors.SurfacePressed,
            "selected" to TelecomandoColors.SurfaceSelected,
            "tab bar" to TelecomandoColors.TabBar,
        )
        backgrounds.forEach { (name, bg) ->
            assertAa(TelecomandoColors.Text, bg, "text on $name")
            assertAa(TelecomandoColors.TextMuted, bg, "muted text on $name")
        }
    }

    @Test
    fun appShortcutLabelsPass() {
        assertAa(TelecomandoColors.BrandLabel, TelecomandoColors.Netflix, "Netflix label")
        assertAa(TelecomandoColors.BrandLabel, TelecomandoColors.YouTube, "YouTube label")
        assertAa(TelecomandoColors.PrimeVideoText, TelecomandoColors.PrimeVideo, "Prime Video label")
    }

    @Test
    fun okLabelKeepsContrastWhilePressed() {
        val pressedOrange = androidx.compose.ui.graphics.lerp(TelecomandoColors.GlowOrange, Color.Black, 0.15f)
        assertAa(TelecomandoColors.Ink, pressedOrange, "OK while pressed")
    }

    @Test
    fun darkTextPassesOnLightAndGlowButtons() {
        listOf(
            TelecomandoColors.Text,
            TelecomandoColors.GlowOrange,
            TelecomandoColors.GlowAmber,
            TelecomandoColors.GlowCyan,
        ).forEach { assertAa(TelecomandoColors.Ink, it, "ink on $it") }
    }
}
