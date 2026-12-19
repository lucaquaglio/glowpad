package com.lucaquaglio.telecomando.core.data

import com.lucaquaglio.telecomando.core.data.ambilight.AmbilightMode
import com.lucaquaglio.telecomando.core.data.ambilight.AmbilightRepository
import com.lucaquaglio.telecomando.core.data.ambilight.AmbilightSwitch
import com.lucaquaglio.telecomando.core.model.PairedTv
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmbilightSwitchTest {
    private var shown: AmbilightMode? = AmbilightMode.Off
    private var accepts = true
    private val tv = PairedTv("192.168.1.20", "Philips 65OLED803", "dev", "key", "ab".repeat(32))
    private val ambilight = object : AmbilightRepository {
        override suspend fun mode(): AmbilightMode? {
            delay(100)
            return shown
        }

        override suspend fun setMode(mode: AmbilightMode): Boolean {
            if (accepts) shown = mode
            return accepts
        }

        override suspend fun brightness(): Int? = null

        override suspend fun setBrightness(value: Int) = false
    }
    private val switch = AmbilightSwitch { ambilight }

    @Test
    fun `turns on following the video, then goes back to the mode it had`() = runTest {
        assertEquals(true, switch.toggle(tv))
        assertEquals(AmbilightMode.FollowVideo, shown)
        shown = AmbilightMode.Lounge
        assertEquals(false, switch.toggle(tv))
        assertEquals(AmbilightMode.Off, shown)
        assertEquals(true, switch.toggle(tv))
        assertEquals(AmbilightMode.Lounge, shown)
        // Another TV has its own.
        shown = AmbilightMode.Off
        assertEquals(true, switch.toggle(tv.copy(deviceId = "other")))
        assertEquals(AmbilightMode.FollowVideo, shown)
    }

    @Test
    fun `a mode the app can't set isn't what it goes back to`() = runTest {
        shown = AmbilightMode.Other
        assertEquals(false, switch.toggle(tv))
        assertEquals(true, switch.toggle(tv))
        assertEquals(AmbilightMode.FollowVideo, shown)
    }

    @Test
    fun `two quick taps undo each other`() = runTest {
        shown = AmbilightMode.Lounge
        val first = async { switch.toggle(tv) }
        val second = async { switch.toggle(tv) }
        assertEquals(listOf(false, true), listOf(first.await(), second.await()))
        assertEquals(AmbilightMode.Lounge, shown)
    }

    @Test
    fun `says when the TV didn't do it`() = runTest {
        accepts = false
        assertNull(switch.toggle(tv))
        shown = null
        assertNull(switch.toggle(tv))
    }
}
