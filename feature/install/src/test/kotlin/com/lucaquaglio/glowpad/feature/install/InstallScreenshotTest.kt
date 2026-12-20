package com.lucaquaglio.glowpad.feature.install

import android.net.Uri
import com.lucaquaglio.glowpad.core.data.install.ApkFile
import com.lucaquaglio.glowpad.core.network.adb.InstallError
import com.lucaquaglio.glowpad.core.network.adb.InstallStep
import com.lucaquaglio.glowpad.core.testing.snapScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w390dp-h844dp-xxhdpi")
class InstallScreenshotTest {
    private val apk = ApkFile(Uri.EMPTY, "player-21.2-armeabi-v7a.apk", 63_400_000)

    private fun snap(name: String, apk: ApkFile?, progress: InstallProgress = InstallProgress.Idle) = snapScreen(name) {
        InstallContent(InstallState("Philips 65OLED803", apk, progress), InstallActions({}, {}, {}))
    }

    @Test
    fun start() = snap("install_start", null)

    @Test
    fun sending() = snap("install_sending", apk, InstallProgress.Running(InstallStep.Sending(0.4f)))

    @Test
    fun approval() = snap("install_approval", apk, InstallProgress.Running(InstallStep.WaitingForApproval))

    @Test
    fun installing() = snap("install_installing", apk, InstallProgress.Running(InstallStep.Installing))

    @Test
    fun failed() = snap("install_failed", apk, InstallProgress.Failed(InstallError.Unreachable))
}
