package com.lucaquaglio.glowpad.feature.install

import android.net.Uri
import com.lucaquaglio.glowpad.core.data.install.ApkFile
import com.lucaquaglio.glowpad.core.data.install.ApkInstaller
import com.lucaquaglio.glowpad.core.model.PairedTv
import com.lucaquaglio.glowpad.core.network.adb.InstallError
import com.lucaquaglio.glowpad.core.network.adb.InstallResult
import com.lucaquaglio.glowpad.core.network.adb.InstallStep
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class InstallViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val tv = PairedTv("192.168.1.20", "Philips 65OLED803", "dev", "key", "ab".repeat(32))
    private val uri = mockk<Uri>()
    private val apk = ApkFile(uri, "app.apk", 10)
    private var readable = true
    private var inspected = CompletableDeferred(Unit)
    private var result = CompletableDeferred<InstallResult>()
    private val targets = mutableListOf<PairedTv>()

    private val installer = object : ApkInstaller {
        override suspend fun inspect(uri: Uri): ApkFile? {
            inspected.await()
            return apk.takeIf { readable }
        }

        override suspend fun install(apk: ApkFile, tv: PairedTv, onStep: (InstallStep) -> Unit): InstallResult {
            targets += tv
            onStep(InstallStep.Sending(0.5f))
            return result.await()
        }
    }
    private val viewModel by lazy { InstallViewModel(installer, flowOf(tv)) }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.expect(apk: ApkFile?, progress: InstallProgress) {
        runCurrent()
        assertEquals(InstallState(tv.name, apk, progress), viewModel.state.value)
    }

    @Test
    fun `an APK is sent to the current TV, and can be tried again`() = runTest(dispatcher) {
        backgroundScope.launch { viewModel.state.collect {} }
        viewModel.pick(uri)
        expect(apk, InstallProgress.Idle)
        viewModel.install()
        expect(apk, InstallProgress.Running(InstallStep.Sending(0.5f)))
        result.complete(InstallResult.Failed(InstallError.Unreachable))
        expect(apk, InstallProgress.Failed(InstallError.Unreachable))
        result = CompletableDeferred(InstallResult.Installed)
        viewModel.install()
        expect(apk, InstallProgress.Installed)
        assertEquals(listOf(tv, tv), targets)
    }

    @Test
    fun `another kind of file can't be installed`() = runTest(dispatcher) {
        backgroundScope.launch { viewModel.state.collect {} }
        readable = false
        viewModel.pick(uri)
        expect(null, InstallProgress.NotAnApk)
        viewModel.install()
        expect(null, InstallProgress.NotAnApk)
        assertEquals(emptyList<PairedTv>(), targets)
    }

    @Test
    fun `while another file is checked the earlier one can't be installed`() = runTest(dispatcher) {
        backgroundScope.launch { viewModel.state.collect {} }
        viewModel.pick(uri)
        expect(apk, InstallProgress.Idle)
        inspected = CompletableDeferred()
        viewModel.pick(uri)
        expect(null, InstallProgress.Idle)
        viewModel.install()
        runCurrent()
        assertEquals(emptyList<PairedTv>(), targets)
    }

    @Test
    fun `cancelling goes back to the picked APK`() = runTest(dispatcher) {
        backgroundScope.launch { viewModel.state.collect {} }
        viewModel.pick(uri)
        runCurrent()
        viewModel.install()
        runCurrent()
        viewModel.cancel()
        expect(apk, InstallProgress.Idle)
    }
}
