package com.lucaquaglio.telecomando.feature.widget

import org.junit.Assert.assertEquals
import org.junit.Test

class TapStatusTest {
    private val status = TapStatus()
    private val sent = WidgetStatus(R.string.widget_sent)

    @Test
    fun `an earlier tap that ends later changes nothing`() {
        val first = status.tapped()
        val second = status.tapped()
        status.show(second, sent)
        status.show(first, WidgetStatus(R.string.widget_failed))
        assertEquals(sent, status.shown.value)
        // Not even when its time is over, with the same text showing.
        status.show(first, null)
        assertEquals(sent, status.shown.value)
        status.show(second, null)
        assertEquals(null, status.shown.value)
    }
}
