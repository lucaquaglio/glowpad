package com.lucaquaglio.glowpad.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.lucaquaglio.glowpad.core.designsystem.theme.GlowpadColors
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
            "ink" to GlowpadColors.Ink,
            "surface" to GlowpadColors.Surface,
            "pressed" to GlowpadColors.SurfacePressed,
            "selected" to GlowpadColors.SurfaceSelected,
            "tab bar" to GlowpadColors.TabBar,
        )
        backgrounds.forEach { (name, bg) ->
            assertAa(GlowpadColors.Text, bg, "text on $name")
            assertAa(GlowpadColors.TextMuted, bg, "muted text on $name")
        }
    }

    @Test
    fun appShortcutLabelsPass() {
        assertAa(GlowpadColors.BrandLabel, GlowpadColors.Netflix, "Netflix label")
        assertAa(GlowpadColors.BrandLabel, GlowpadColors.YouTube, "YouTube label")
        assertAa(GlowpadColors.PrimeVideoText, GlowpadColors.PrimeVideo, "Prime Video label")
    }

    @Test
    fun okLabelKeepsContrastWhilePressed() {
        val pressedOrange = androidx.compose.ui.graphics.lerp(GlowpadColors.GlowOrange, Color.Black, 0.15f)
        assertAa(GlowpadColors.Ink, pressedOrange, "OK while pressed")
    }

    @Test
    fun darkTextPassesOnLightAndGlowButtons() {
        listOf(
            GlowpadColors.Text,
            GlowpadColors.GlowOrange,
            GlowpadColors.GlowAmber,
            GlowpadColors.GlowCyan,
        ).forEach { assertAa(GlowpadColors.Ink, it, "ink on $it") }
    }
}
