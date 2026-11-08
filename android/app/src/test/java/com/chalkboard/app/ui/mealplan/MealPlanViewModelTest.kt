package com.chalkboard.app.ui.mealplan

import com.chalkboard.app.data.cookbook.RecipeDao
import com.chalkboard.app.data.cookbook.RecipeEntity
import com.chalkboard.app.data.mealplan.MealPlanEntry
import com.chalkboard.app.data.mealplan.MealPlanEntryDao
import com.chalkboard.app.data.mealplan.MealPlanRepository
import com.chalkboard.app.data.mealplan.MealPlanSyncStateDao
import com.chalkboard.app.data.remote.ChalkboardApi
import com.chalkboard.app.data.shopping.AggregateResponse
import com.chalkboard.app.data.shopping.AisleDto
import com.chalkboard.app.data.shopping.LineItemDto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class MealPlanViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val entriesFlow = MutableStateFlow<List<MealPlanEntry>>(emptyList())
    private val capturedUpserts = mutableListOf<MealPlanEntry>()
    private val capturedDeletes = mutableListOf<String>()

    private val entryDao = object : MealPlanEntryDao {
        override fun observeAll(): Flow<List<MealPlanEntry>> = entriesFlow
        override suspend fun getRange(start: String, end: String): List<MealPlanEntry> = emptyList()
        override suspend fun getAll(): List<MealPlanEntry> = entriesFlow.value
        override suspend fun upsert(entry: MealPlanEntry) {
            capturedUpserts += entry
            entriesFlow.value = entriesFlow.value + entry
        }
        override suspend fun upsertAll(entries: List<MealPlanEntry>) {
            entries.forEach { upsert(it) }
        }
        override suspend fun delete(id: String) {
            capturedDeletes += id
            entriesFlow.value = entriesFlow.value.filterNot { it.id == id }
        }
    }

    private val syncStateDao = object : MealPlanSyncStateDao {
        override suspend fun cursor(): Long? = 0L
        override suspend fun save(state: com.chalkboard.app.data.mealplan.MealPlanSyncState) {}
        override suspend fun clear() {}
    }

    private val shoppingResponse = AggregateResponse(
        aisles = listOf(AisleDto("Produce", listOf(LineItemDto("carrots", 2.0, "cups")))),
        ungrouped = emptyList(),
    )

    private val api = object : ChalkboardApi by noopApi() {
        override suspend fun mealPlanShoppingList(
            request: com.chalkboard.app.data.mealplan.MealPlanShoppingListRequest,
        ): Response<AggregateResponse> = Response.success(shoppingResponse)
    }

    private val recipeDao = object : RecipeDao {
        override fun observeAll(): Flow<List<RecipeEntity>> = flowOf(emptyList())
        override suspend fun findById(id: String): RecipeEntity? = null
        override suspend fun getAll(): List<RecipeEntity> = emptyList()
        override suspend fun count(): Int = 0
        override suspend fun upsert(recipe: RecipeEntity) {}
    }

    private lateinit var vm: MealPlanViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        val repo = MealPlanRepository(api = api, entryDao = entryDao, syncStateDao = syncStateDao)
        val listRepo = com.chalkboard.app.data.shopping.ShoppingListRepository(
            com.chalkboard.app.data.shopping.unusedApi,
            com.chalkboard.app.data.shopping.FakeShoppingListDao(),
        )
        vm = MealPlanViewModel(repo = repo, recipeDao = recipeDao, listRepo = listRepo)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
    }

    @Test
    fun addEntryAppearsInState() = runTest(dispatcher) {
        val date = LocalDate.of(2026, 8, 25)
        vm.addEntry("recipe-1", date, "dinner")
        advanceUntilIdle()

        assertEquals(1, capturedUpserts.size)
        assertEquals("recipe-1", capturedUpserts[0].recipeId)
        assertEquals("dinner", capturedUpserts[0].mealType)
        assertEquals("2026-08-25", capturedUpserts[0].plannedDate)
    }

    @Test
    fun removeEntryCallsDelete() = runTest(dispatcher) {
        val entry = MealPlanEntry(
            id = "e1", recipeId = "r1", plannedDate = "2026-08-25",
            mealType = "lunch", servings = 2, updatedTs = 0L, deleted = false, rowVersion = 0L,
        )
        entriesFlow.value = listOf(entry)

        vm.removeEntry("e1")
        advanceUntilIdle()

        assertTrue(capturedDeletes.contains("e1"))
    }

    @Test
    fun addToShoppingListPopulatesResult() = runTest(dispatcher) {
        val collector = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.addToShoppingList(LocalDate.of(2026, 8, 25))
        advanceUntilIdle()

        val result = vm.uiState.value.shoppingResult
        assertNotNull(result)
        assertEquals(1, result!!.aisles.size)
        assertEquals("Produce", result.aisles[0].name)
        collector.cancel()
    }

    @Test
    fun weekNavigationChangesWeekStart() = runTest(dispatcher) {
        val collector = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        val initial = vm.uiState.value.weekStart
        vm.nextWeek()
        advanceUntilIdle()
        assertEquals(initial.plusWeeks(1), vm.uiState.value.weekStart)

        vm.previousWeek()
        advanceUntilIdle()
        assertEquals(initial, vm.uiState.value.weekStart)
        collector.cancel()
    }
}

private fun noopApi(): ChalkboardApi = java.lang.reflect.Proxy.newProxyInstance(
    ChalkboardApi::class.java.classLoader,
    arrayOf(ChalkboardApi::class.java),
) { _, method, _ ->
    throw UnsupportedOperationException("noopApi: ${method.name}")
} as ChalkboardApi
