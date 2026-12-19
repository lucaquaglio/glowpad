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
    private val store = DataStorePairingStore(MemoryDataStore())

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
        store.select(living.host)
        assertEquals(living, store.currentTv.first())
        store.select("192.168.1.99")
        assertEquals(living, store.currentTv.first())
    }

    @Test
    fun `a new name changes nothing else`() = runTest {
        pairBoth()
        store.rename(living.host, "Salotto")
        assertEquals(listOf(living.copy(name = "Salotto"), bedroom), store.all.first())
        assertEquals(bedroom, store.currentTv.first())
    }

    @Test
    fun `forgetting the current TV moves on to another one`() = runTest {
        pairBoth()
        store.forget(bedroom.host)
        assertEquals(living, store.currentTv.first())
        store.forget(living.host)
        assertNull(store.currentTv.first())
        assertEquals(emptyList<PairedTv>(), store.all.first())
    }

    @Test
    fun `forgetting another TV keeps the current one`() = runTest {
        pairBoth()
        store.forget(living.host)
        assertEquals(bedroom, store.currentTv.first())
    }

    @Test
    fun `a TV that moved keeps its name, its credentials and its place`() = runTest {
        pairBoth()
        store.move(bedroom, "192.168.1.50")
        assertEquals(listOf(living, bedroom.copy(host = "192.168.1.50")), store.all.first())
        assertEquals(bedroom.copy(host = "192.168.1.50"), store.currentTv.first())
    }

    @Test
    fun `two TVs whose addresses were swapped are both kept`() = runTest {
        pairBoth()
        store.move(bedroom, living.host)
        assertEquals(
            listOf(living.copy(host = bedroom.host), bedroom.copy(host = living.host)),
            store.all.first(),
        )
        assertEquals(bedroom.copy(host = living.host), store.currentTv.first())
    }

    @Test
    fun `a TV forgotten or paired again during the search isn't moved`() = runTest {
        pairBoth()
        store.forget(living.host)
        store.move(living, "192.168.1.50")
        store.move(bedroom.copy(authKey = "old key"), "192.168.1.50")
        assertEquals(listOf(bedroom), store.all.first())
    }

    private class MemoryDataStore : DataStore<StoredPairings> {
        override val data = MutableStateFlow(StoredPairings())

        override suspend fun updateData(transform: suspend (t: StoredPairings) -> StoredPairings): StoredPairings =
            transform(data.value).also { data.value = it }
    }
}
