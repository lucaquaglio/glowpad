package com.lucaquaglio.telecomando.benchmark

import android.os.Build
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import java.io.ByteArrayOutputStream

internal const val APP = "com.lucaquaglio.telecomando"

private const val TIMEOUT_MILLIS = 20_000L
private const val ADDRESS = "10.0.2.2"
private const val PIN = "1234"

/**
 * Deletes the app's data: a pairing with a fake TV that has restarted since no longer works. Also grants what
 * Android 17 asks for before the app may look for TVs.
 */
internal fun forgetEverything() {
    val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    device.executeShellCommand("pm clear $APP")
    if (Build.VERSION.SDK_INT >= ANDROID_17) {
        device.executeShellCommand("pm grant $APP android.permission.ACCESS_LOCAL_NETWORK")
    }
}

private const val ANDROID_17 = 37

/** Opens the app on the remote. The first time it pairs with `tools/fake-tv`, which must run with `--pin 1234`. */
internal fun MacrobenchmarkScope.openRemote() {
    pressHome()
    startActivityAndWait()
    val paired = device.wait(Until.hasObject(By.descContains(", Connected")), PAIRED_TIMEOUT_MILLIS)
    if (!paired) pair()
}

private const val PAIRED_TIMEOUT_MILLIS = 5_000L

private fun MacrobenchmarkScope.pair() {
    // The list moves the address field until the search is over.
    await(By.text("Search again"))
    hideKeyboard()
    await(By.clazz("android.widget.EditText")).text = ADDRESS
    await(By.text("Add")).click()
    await(By.textContains("$ADDRESS ·"))
    await(By.text("Continue")).click()
    // Until then the field takes no text.
    await(By.textStartsWith("A 4-digit code is now on your TV"))
    // Typed into the focused field: setting its text from here has no effect on this one.
    await(By.clazz("android.widget.EditText").focused(true))
    device.executeShellCommand("input text $PIN")
    await(By.text(PIN))
    // Like Done on the keyboard, which may cover the button.
    device.pressEnter()
    await(By.descContains(", Connected"))
}

/** An open keyboard covers the address field, which then counts as not on the screen. */
private fun MacrobenchmarkScope.hideKeyboard() {
    if ("mInputShown=true" in device.executeShellCommand("dumpsys input_method")) device.pressBack()
}

/** The other two tabs, and a key. */
internal fun MacrobenchmarkScope.lookAround() {
    await(By.text("Ambilight")).click()
    await(By.text("Follow video"))
    await(By.text("Sources")).click()
    await(By.text("HDMI 1"))
    await(By.text("Remote")).click()
    await(By.desc("Volume up")).click()
    device.waitForIdle()
}

private fun MacrobenchmarkScope.await(selector: BySelector) =
    checkNotNull(device.wait(Until.findObject(selector), TIMEOUT_MILLIS)) {
        val screen = ByteArrayOutputStream().also(device::dumpWindowHierarchy)
        "Never appeared: $selector on $screen"
    }
