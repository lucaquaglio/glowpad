package com.lucaquaglio.telecomando.core.data

import androidx.datastore.core.DataStore
import com.lucaquaglio.telecomando.core.data.store.DataStorePairingStore
import com.lucaquaglio.telecomando.core.data.store.StoredPairings
import com.lucaquaglio.telecomando.core.model.PairedTv
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PairedTvsTest {
    private val living = tv("192.168.1.20", "Living room")
    private val bedroom = tv("192.168.1.31", "Bedroom")
    private val dataStore = MemoryDataStore()
    private val data get() = dataStore.data
    private val store = DataStorePairingStore(dataStore)

    private fun tv(host: String, name: String) = PairedTv(host, name, "dev", "key of $name", "ab".repeat(32))

    private suspend fun pairBoth() {
        store.save(living)
        store.save(bedroom)
    }

    @Test
    fun `a second TV is added and the remote can go back to the first`() = runTest {
        pairBoth()
        assertEquals(listOf(living, bedroom), store.all.first())
        assertEquals(bedroom, store.currentTv.first())
        store.select(living.id)
        assertEquals(living, store.currentTv.first())
        store.select("unknown")
        assertEquals(living, store.currentTv.first())
    }

    @Test
    fun `a new name changes nothing else`() = runTest {
        pairBoth()
        store.rename(living.id, "Salotto")
        assertEquals(listOf(living.copy(name = "Salotto"), bedroom), store.all.first())
        assertEquals(bedroom, store.currentTv.first())
    }

    @Test
    fun `forgetting the current TV moves on to another one`() = runTest {
        pairBoth()
        store.forget(bedroom.id)
        assertEquals(living, store.currentTv.first())
        store.forget(living.id)
        assertNull(store.currentTv.first())
        assertEquals(emptyList<PairedTv>(), store.all.first())
    }

    @Test
    fun `forgetting another TV keeps the current one`() = runTest {
        pairBoth()
        store.forget(living.id)
        assertEquals(bedroom, store.currentTv.first())
    }

    @Test
    fun `a TV that moved keeps its name, its credentials and its place`() = runTest {
        pairBoth()
        store.move(bedroom.id, "192.168.1.50")
        assertEquals(listOf(living, bedroom.copy(host = "192.168.1.50")), store.all.first())
        assertEquals(bedroom.copy(host = "192.168.1.50"), store.currentTv.first())
    }

    @Test
    fun `a TV found at another TV's old address leaves that one alone`() = runTest {
        pairBoth()
        store.move(bedroom.id, living.host)
        val moved = bedroom.copy(host = living.host)
        assertEquals(listOf(living, moved), store.all.first())
        assertEquals(moved, store.currentTv.first())
        store.forget(living.id)
        assertEquals(listOf(moved), store.all.first())
    }

    @Test
    fun `a new TV at a saved address doesn't replace the one that had it`() = runTest {
        pairBoth()
        val kitchen = tv(living.host, "Kitchen").copy(certificateSha256 = "cd".repeat(32))
        store.save(kitchen)
        assertEquals(listOf(living, bedroom, kitchen), store.all.first())
        assertEquals(kitchen, store.currentTv.first())
    }

    @Test
    fun `pairing the same TV again replaces its credentials`() = runTest {
        pairBoth()
        val again = living.copy(authKey = "new key")
        store.save(again)
        assertEquals(listOf(bedroom, again), store.all.first())
    }

    @Test
    fun `a TV forgotten during the search doesn't come back`() = runTest {
        pairBoth()
        store.forget(living.id)
        store.move(living.id, "192.168.1.50")
        assertEquals(listOf(bedroom), store.all.first())
    }

    @Test
    fun `the current TV saved by its address is still the current one`() = runTest {
        pairBoth()
        data.value = data.value.copy(currentHost = living.host, currentId = null)
        assertEquals(living, store.currentTv.first())
        store.move(living.id, "192.168.1.50")
        assertEquals(living.copy(host = "192.168.1.50"), store.currentTv.first())
        store.forget(bedroom.id)
        assertEquals(living.copy(host = "192.168.1.50"), store.currentTv.first())
    }

    private class MemoryDataStore : DataStore<StoredPairings> {
        override val data = MutableStateFlow(StoredPairings())

        override suspend fun updateData(transform: suspend (t: StoredPairings) -> StoredPairings): StoredPairings =
            transform(data.value).also { data.value = it }
    }
}
