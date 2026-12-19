package com.lucaquaglio.telecomando.feature.pairing

import com.lucaquaglio.telecomando.core.data.store.PairedTvs
import com.lucaquaglio.telecomando.core.model.PairedTv
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class TvsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val tv = PairedTv("192.168.1.20", "Philips 65OLED803", "dev", "key", "ab".repeat(32))
    private val current = MutableStateFlow<PairedTv?>(tv)
    private var diskFull = false
    private val calls = mutableListOf<String>()

    private val store = object : PairedTvs {
        override val all = MutableStateFlow(listOf(tv))

        private fun record(call: String) {
            if (diskFull) throw IOException("disk full")
            calls += call
        }

        override suspend fun select(host: String) = record("select $host")

        override suspend fun rename(host: String, name: String) = record("rename $host $name")

        override suspend fun forget(host: String) = record("forget $host")

        override suspend fun move(tv: PairedTv, host: String) = record("move $host")
    }
    private val viewModel by lazy { TvsViewModel(store, current) }

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a name is trimmed and a blank one ignored`() = runTest(dispatcher) {
        viewModel.rename(tv, "  Salotto ")
        viewModel.rename(tv, "   ")
        runCurrent()
        assertEquals(listOf("rename 192.168.1.20 Salotto"), calls)
    }

    @Test
    fun `a change that can't be saved says so until one works`() = runTest(dispatcher) {
        backgroundScope.launch { viewModel.state.collect {} }
        diskFull = true
        viewModel.forget(tv)
        runCurrent()
        assertEquals(TvsState(listOf(tv), tv.host, failed = true), viewModel.state.value)
        diskFull = false
        viewModel.select(tv)
        runCurrent()
        assertEquals(TvsState(listOf(tv), tv.host), viewModel.state.value)
        assertEquals(listOf("select 192.168.1.20"), calls)
    }
}
