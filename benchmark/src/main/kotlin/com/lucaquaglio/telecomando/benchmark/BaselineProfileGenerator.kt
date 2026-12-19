package com.lucaquaglio.telecomando.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Records what Android compiles when the app is installed, instead of on its first runs. See the README. */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Before
    fun startUnpaired() = forgetEverything()

    @Test
    fun startup() = rule.collect(APP, includeInStartupProfile = true) { openRemote() }

    @Test
    fun tabs() = rule.collect(APP) {
        openRemote()
        lookAround()
    }
}
