package org.greensidegaming.chalkboard.data.shopping

import org.greensidegaming.chalkboard.data.remote.ChalkboardApi
import java.lang.reflect.Proxy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

internal class FakeShoppingListDao : ShoppingListDao {
    val rows = MutableStateFlow<Map<String, ShoppingListItem>>(emptyMap())

    override fun observeLive(): Flow<List<ShoppingListItem>> =
        rows.map { m -> m.values.filter { !it.deleted } }

    override suspend fun getLive() = rows.value.values.filter { !it.deleted }
    override suspend fun getPending() = rows.value.values.filter { it.rowVersion == 0L }
    override suspend fun get(id: String) = rows.value[id]
    override suspend fun upsert(item: ShoppingListItem) {
        rows.value = rows.value + (item.id to item)
    }
    override suspend fun upsertAll(items: List<ShoppingListItem>) = items.forEach { upsert(it) }
    override suspend fun cursor(): Long? = null
    override suspend fun saveState(state: ShoppingListSyncState) {}
    override suspend fun clearItems() {
        rows.value = emptyMap()
    }
    override suspend fun clearState() {}
}

internal val unusedApi: ChalkboardApi = Proxy.newProxyInstance(
    ChalkboardApi::class.java.classLoader,
    arrayOf(ChalkboardApi::class.java),
) { _, _, _ -> error("api not expected in this test") } as ChalkboardApi

class ShoppingListRepositoryTest {
    private val dao = FakeShoppingListDao()
    private var mutations = 0
    private val repo = ShoppingListRepository(unusedApi, dao) { mutations++ }

    @Test
    fun addTrimsAndIgnoresBlank() = runBlocking {
        repo.add("  milk ", " 2 L ")
        repo.add("   ")
        val live = dao.getLive()
        assertEquals(1, live.size)
        assertEquals("milk", live[0].name)
        assertEquals("2 L", live[0].quantity)
        assertEquals(0L, live[0].rowVersion)
        assertEquals(1, mutations)
    }

    @Test
    fun addingTheSameItemAgainUpdatesTheAmount() = runBlocking {
        repo.add("Bread", "1")
        repo.add(" bread ", "2")
        val live = dao.getLive()
        assertEquals(1, live.size)
        assertEquals("3", live[0].quantity)
    }

    @Test
    fun addingADifferentUnitJoinsAmountsAndUntick() = runBlocking {
        repo.add("Milk", "1 gallon")
        dao.upsert(dao.getLive().single().copy(checked = true))
        repo.add("milk", "2 cartons")
        val line = dao.getLive().single()
        assertEquals("1 gallon + 2 cartons", line.quantity)
        assertFalse(line.checked)
    }

    @Test
    fun addingWithNoAmountKeepsTheExistingAmount() = runBlocking {
        repo.add("Eggs", "12")
        repo.add("Eggs")
        assertEquals("12", dao.getLive().single().quantity)
    }

    @Test
    fun addAllSkipsNamesAlreadyOnList() = runBlocking {
        repo.add("Flour")
        val added = repo.addAll(
            listOf(LineItemDto("flour", 200.0, "g"), LineItemDto("eggs", 3.0, "")),
        ) { "Baking" }
        assertEquals(1, added)
        val eggs = dao.getLive().single { it.name == "eggs" }
        assertEquals("3", eggs.quantity)
        assertEquals("Baking", eggs.aisle)
    }

    @Test
    fun setQuantityEditsAndMarksPending() = runBlocking {
        repo.add("salt", "1")
        val id = dao.getLive().single().id
        repo.setQuantity(id, " 3 tsp ")
        val item = dao.getLive().single()
        assertEquals("3 tsp", item.quantity)
        assertEquals(0L, item.rowVersion)
    }

    @Test
    fun zeroQuantityLeavesQuantityBlank() = runBlocking {
        repo.addAll(listOf(LineItemDto("salt", 0.0, "")))
        assertEquals("", dao.getLive().single().quantity)
    }

    @Test
    fun moveChangesAisleEvenWhenLearningFails() = runBlocking {
        repo.add("yogurt", aisle = "Dairy")
        val id = dao.getLive().single().id
        repo.setAisle(id, " Snacks ")
        val moved = dao.get(id)!!
        assertEquals("Snacks", moved.aisle)
        assertEquals(0L, moved.rowVersion)
    }

    @Test
    fun clearLocalLeavesNothingToUpload() = runBlocking {
        repo.add("milk")
        repo.clearLocal()
        assertTrue(dao.getPending().isEmpty())
    }

    @Test
    fun checkRemoveAndClear() = runBlocking {
        repo.add("a")
        repo.add("b")
        val (a, b) = dao.getLive().sortedBy { it.name }
        repo.setChecked(a.id, true)
        assertTrue(dao.get(a.id)!!.checked)
        repo.remove(b.id)
        assertTrue(dao.get(b.id)!!.deleted)
        repo.clearChecked()
        assertTrue(dao.getLive().isEmpty())
        assertFalse(dao.getPending().isEmpty())
    }
}
