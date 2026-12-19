package com.lucaquaglio.glowpad.feature.ambilight

import com.lucaquaglio.glowpad.core.data.ambilight.AmbilightMode
import com.lucaquaglio.glowpad.core.designsystem.component.AmbilightGlow
import com.lucaquaglio.glowpad.core.designsystem.theme.GlowpadColors
import com.lucaquaglio.glowpad.core.network.ambilight.TvColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class AmbilightLookTest {
    @Test
    fun `the halo follows mode and brightness`() {
        assertEquals(AmbilightGlow.None, AmbilightState().glow)
        assertEquals(AmbilightGlow.None, AmbilightState(AmbilightMode.Off, 8).glow)
        assertEquals(AmbilightGlow.lounge(0.8f), AmbilightState(AmbilightMode.Lounge, 8).glow)
        assertNotEquals(AmbilightGlow.lounge(0f), AmbilightState(AmbilightMode.Lounge, 0).glow)
    }

    @Test
    fun `a dark color from the TV isn't used as the accent`() {
        val blue = Swatch.Blue.tvColor
        assertEquals(blue.toColor(), AmbilightState(AmbilightMode.FixedColor(blue)).accent)
        val darkBlue = AmbilightMode.FixedColor(TvColor(170, 255, 80))
        assertEquals(GlowpadColors.Text, AmbilightState(darkBlue).accent)
    }
}
