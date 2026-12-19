package com.lucaquaglio.telecomando.core.data

import com.lucaquaglio.telecomando.core.data.ambilight.AmbilightMode
import com.lucaquaglio.telecomando.core.data.ambilight.AmbilightRepository
import com.lucaquaglio.telecomando.core.data.ambilight.AmbilightSwitch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AmbilightSwitchTest {
    private var shown: AmbilightMode? = AmbilightMode.Off
    private var accepts = true
    private val switch = AmbilightSwitch(
        object : AmbilightRepository {
            override suspend fun mode() = shown

            override suspend fun setMode(mode: AmbilightMode): Boolean {
                if (accepts) shown = mode
                return accepts
            }

            override suspend fun brightness(): Int? = null

            override suspend fun setBrightness(value: Int) = false
        },
    )

    @Test
    fun `turns on following the video, then goes back to the mode it had`() = runTest {
        assertEquals(true, switch.toggle())
        assertEquals(AmbilightMode.FollowVideo, shown)
        shown = AmbilightMode.Lounge
        assertEquals(false, switch.toggle())
        assertEquals(AmbilightMode.Off, shown)
        assertEquals(true, switch.toggle())
        assertEquals(AmbilightMode.Lounge, shown)
    }

    @Test
    fun `a mode the app can't set isn't what it goes back to`() = runTest {
        shown = AmbilightMode.Other
        assertEquals(false, switch.toggle())
        assertEquals(true, switch.toggle())
        assertEquals(AmbilightMode.FollowVideo, shown)
    }

    @Test
    fun `says when the TV didn't do it`() = runTest {
        accepts = false
        assertNull(switch.toggle())
        shown = null
        assertNull(switch.toggle())
    }
}
