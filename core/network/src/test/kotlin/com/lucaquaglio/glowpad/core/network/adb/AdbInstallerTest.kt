package com.lucaquaglio.glowpad.core.network.adb

import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AdbInstallerTest {
    private val tv = FakeAdbd()
    private val key = AdbKey.generate()

    // Not a multiple of the packet size, so the last packet is shorter.
    private val apk = Random(1).nextBytes(200_001)
    private val steps = CopyOnWriteArrayList<InstallStep>()

    @AfterEach
    fun stop() = tv.close()

    private suspend fun install(
        source: ApkSource = ApkSource(apk.size.toLong()) { ByteArrayInputStream(apk) },
        key: AdbKey = this.key,
        approvalTimeout: Duration = 20.seconds,
    ): InstallResult {
        steps.clear()
        return AdbInstaller(tv.port, approvalTimeout).install("127.0.0.1", key, source) { steps += it }
    }

    private fun failed(error: InstallError) = InstallResult.Failed(error)

    @Test
    fun `a new phone is approved, and the whole APK arrives`() = runBlocking {
        assertEquals(InstallResult.Installed, install())
        assertArrayEquals(apk, tv.received)
        assertEquals(listOf("exec:cmd package install -r -S 200001"), tv.services.toList())
        assertEquals(listOf(InstallStep.Connecting, InstallStep.WaitingForApproval), steps.take(2))
        assertEquals(listOf(InstallStep.Sending(1f), InstallStep.Installing), steps.takeLast(2))
    }

    @Test
    fun `a phone the TV knows isn't asked about again, also after a restart`() = runBlocking {
        install()
        assertEquals(InstallResult.Installed, install(key = AdbKey.decode(key.encoded())))
        assertFalse(InstallStep.WaitingForApproval in steps)
    }

    @Test
    fun `a request that nobody accepts fails`() = runBlocking {
        tv.approves = false
        assertEquals(failed(InstallError.NotApproved), install(approvalTimeout = 300.milliseconds))
    }

    @Test
    fun `the TV's reason is passed on, also when it stops halfway`() = runBlocking {
        tv.answer = "Failure [INSTALL_FAILED_OLDER_SDK: needs 30]\n"
        assertEquals(failed(InstallError.Refused("INSTALL_FAILED_OLDER_SDK")), install())
        tv.refusesAfter = 1
        assertEquals(failed(InstallError.Refused("INSTALL_FAILED_OLDER_SDK")), install())
        assertTrue(tv.received.size < apk.size)
    }

    @Test
    fun `an unreadable or shortened file isn't blamed on the connection`() = runBlocking {
        assertEquals(failed(InstallError.Unreadable), install(ApkSource(10) { throw IOException("gone") }))
        val short = ApkSource(apk.size + 1L) { ByteArrayInputStream(apk) }
        assertEquals(failed(InstallError.Unreadable), install(short))
    }

    @Test
    fun `a TV without the needed service, or without debugging, says so`() = runBlocking {
        tv.features = "shell_v2"
        assertEquals(failed(InstallError.Unsupported), install())
        tv.close()
        assertEquals(failed(InstallError.Unreachable), install())
    }

    @Test
    fun `answers that no TV would give end in an error`() = runBlocking {
        tv.answer = "x".repeat(100_000)
        assertEquals(failed(InstallError.Interrupted), install())
        tv.token = ByteArray(500)
        assertEquals(failed(InstallError.Unsupported), install())
    }

    @Test
    fun `cancelling doesn't wait for a file that is stuck`() = runBlocking {
        val release = CountDownLatch(1)
        val stuck = ApkSource(10) {
            release.await()
            throw IOException("too late")
        }
        val job = launch(Dispatchers.Default) { install(stuck) }
        withTimeout(10.seconds) {
            while (tv.services.isEmpty()) delay(10.milliseconds)
            job.cancel()
            job.join()
        }
        release.countDown()
    }

    @Test
    fun `a write that takes too long is noticed, a finished one isn't`() = runBlocking {
        val watch = WriteWatch(100.milliseconds)
        watch.write {}
        assertNull(withTimeoutOrNull(300.milliseconds) { watch.awaitStuck() })
        val release = CountDownLatch(1)
        val writer = launch(Dispatchers.IO) { watch.write { release.await() } }
        withTimeout(10.seconds) { watch.awaitStuck() }
        release.countDown()
        writer.join()
    }

    @Test
    fun `cancelling hangs up at once`() = runBlocking {
        tv.stallsAfter = 1
        val job = launch(Dispatchers.Default) { install() }
        withTimeout(10.seconds) {
            while (steps.none { it is InstallStep.Sending }) delay(10.milliseconds)
            job.cancel()
            job.join()
            while (!tv.hungUp) delay(10.milliseconds)
        }
    }
}
