package com.lucaquaglio.telecomando.feature.widget

import com.lucaquaglio.telecomando.core.model.PairedTv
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

    @Test
    fun `a result isn't shown under another TV's name`() {
        val tv = PairedTv("192.168.1.20", "Living room", "dev", "key", "ab".repeat(32))
        val status = sent.copy(tvId = tv.id)
        assertEquals(true, status.isAbout(tv.copy(name = "Kitchen")))
        assertEquals(false, status.isAbout(tv.copy(deviceId = "other")))
        assertEquals(false, status.isAbout(null))
    }
}
