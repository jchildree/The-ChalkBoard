package org.greensidegaming.chalkboard.ui.mealplan

import org.greensidegaming.chalkboard.data.cookbook.RecipeDao
import org.greensidegaming.chalkboard.data.cookbook.RecipeEntity
import org.greensidegaming.chalkboard.data.mealplan.MealPlanEntry
import org.greensidegaming.chalkboard.data.mealplan.MealPlanEntryDao
import org.greensidegaming.chalkboard.data.mealplan.MealPlanRepository
import org.greensidegaming.chalkboard.data.mealplan.MealPlanSyncStateDao
import org.greensidegaming.chalkboard.data.remote.ChalkboardApi
import org.greensidegaming.chalkboard.data.shopping.AggregateResponse
import org.greensidegaming.chalkboard.data.shopping.AisleDto
import org.greensidegaming.chalkboard.data.shopping.LineItemDto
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
        override suspend fun getRange(start: String, end: String): List<MealPlanEntry> =
            entriesFlow.value.filter { !it.deleted && it.plannedDate >= start && it.plannedDate <= end }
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
        override suspend fun deleteAll() {
            entriesFlow.value = emptyList()
        }
    }

    private val syncStateDao = object : MealPlanSyncStateDao {
        override suspend fun cursor(): Long? = 0L
        override suspend fun save(state: org.greensidegaming.chalkboard.data.mealplan.MealPlanSyncState) {}
        override suspend fun clear() {}
    }

    private val shoppingResponse = AggregateResponse(
        aisles = listOf(AisleDto("Produce", listOf(LineItemDto("carrots", 2.0, "cups")))),
        ungrouped = emptyList(),
    )

    private var aggregateRequest: org.greensidegaming.chalkboard.data.shopping.AggregateRequest? = null

    private val api = object : ChalkboardApi by noopApi() {
        override suspend fun aggregateShopping(
            request: org.greensidegaming.chalkboard.data.shopping.AggregateRequest,
        ): Response<AggregateResponse> {
            aggregateRequest = request
            return Response.success(shoppingResponse)
        }
    }

    private val recipeDao = object : RecipeDao {
        override fun observeAll(): Flow<List<RecipeEntity>> = flowOf(emptyList())
        override suspend fun findById(id: String): RecipeEntity? = null
        override suspend fun getAll(): List<RecipeEntity> = listOf(
            RecipeEntity(
                id = "seed-carrots", title = "Carrots", description = "", minutes = 5,
                ingredients = emptyList(), steps = emptyList(), allergens = emptyList(),
                cuisine = "", protein = "", cookSource = ">> servings: 2\n@carrots{2%cup}",
                updatedTs = 0L, deleted = false, rowVersion = 0L,
            ),
        )
        override suspend fun count(): Int = 0
        override suspend fun upsert(recipe: RecipeEntity) {}
    }

    private lateinit var vm: MealPlanViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        val repo = MealPlanRepository(api = api, entryDao = entryDao, syncStateDao = syncStateDao)
        val listRepo = org.greensidegaming.chalkboard.data.shopping.ShoppingListRepository(
            org.greensidegaming.chalkboard.data.shopping.unusedApi,
            org.greensidegaming.chalkboard.data.shopping.FakeShoppingListDao(),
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

        val tombstone = capturedUpserts.last { it.id == "e1" }
        assertTrue(tombstone.deleted)
        assertEquals(0L, tombstone.rowVersion)
    }

    @Test
    fun addToShoppingListPopulatesResult() = runTest(dispatcher) {
        val collector = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        entriesFlow.value = listOf(
            MealPlanEntry(
                id = "e1", recipeId = "seed-carrots", plannedDate = "2026-08-26",
                mealType = "dinner", servings = 6, updatedTs = 0L, deleted = false, rowVersion = 0L,
            ),
        )
        vm.addToShoppingList(LocalDate.of(2026, 8, 25))
        advanceUntilIdle()

        val sent = aggregateRequest!!
        assertEquals(1, sent.inline.size)
        assertEquals(3.0, sent.inline[0].scale, 0.0001)

        val result = vm.uiState.value.shoppingResult
        assertNotNull(result)
        assertEquals(1, result!!.aisles.size)
        assertEquals("Produce", result.aisles[0].name)
        collector.cancel()
    }

    private fun planned(id: String, date: String, meal: String) = MealPlanEntry(
        id = id, recipeId = "seed-carrots", plannedDate = date, mealType = meal,
        servings = 2, updatedTs = 0L, deleted = false, rowVersion = 5L,
    )

    @Test
    fun clearWeekSoftDeletesOnlyThatWeek() = runTest(dispatcher) {
        entriesFlow.value = listOf(
            planned("a", "2026-08-25", "dinner"),
            planned("b", "2026-08-30", "lunch"),
            planned("c", "2026-09-02", "lunch"),
        )

        vm.clearWeek(LocalDate.of(2026, 8, 24))
        advanceUntilIdle()

        val cleared = capturedUpserts.filter { it.deleted }.map { it.id }.toSet()
        assertEquals(setOf("a", "b"), cleared)
        assertTrue(capturedUpserts.filter { it.deleted }.all { it.rowVersion == 0L })
    }

    @Test
    fun pickingIntoFilledSlotReplacesTheOldMeal() = runTest(dispatcher) {
        entriesFlow.value = listOf(planned("old", "2026-08-25", "dinner"))

        vm.addEntry("seed-carrots", LocalDate.of(2026, 8, 25), "dinner")
        advanceUntilIdle()

        assertTrue(capturedUpserts.any { it.id == "old" && it.deleted })
        assertTrue(capturedUpserts.any { it.id != "old" && !it.deleted && it.mealType == "dinner" })
    }

    @Test
    fun spinDinnersFillsOnlyEmptyDays() = runTest(dispatcher) {
        entriesFlow.value = listOf(planned("keep", "2026-08-25", "dinner"))

        vm.spinDinners(LocalDate.of(2026, 8, 24))
        advanceUntilIdle()

        val added = capturedUpserts.filter { !it.deleted && it.mealType == "dinner" }
        assertEquals(6, added.size)
        assertTrue(added.none { it.plannedDate == "2026-08-25" })
        assertTrue(capturedUpserts.none { it.id == "keep" })
    }

    @Test
    fun spinSlotAddsOneEntry() = runTest(dispatcher) {
        vm.spinSlot(LocalDate.of(2026, 8, 26), "lunch")
        advanceUntilIdle()

        assertEquals(1, capturedUpserts.size)
        assertEquals("lunch", capturedUpserts[0].mealType)
        assertEquals("2026-08-26", capturedUpserts[0].plannedDate)
    }

    @Test
    fun pickSpinSkipsAvoidedAllergensAndUsedRecipes() {
        fun r(id: String, allergens: List<String>) = RecipeEntity(
            id = id, title = id, description = "", minutes = 5,
            ingredients = emptyList(), steps = emptyList(), allergens = allergens,
            cuisine = "", protein = "", cookSource = "",
            updatedTs = 0L, deleted = false, rowVersion = 0L,
        )
        val recipes = listOf(r("nut", listOf("peanut")), r("a", emptyList()), r("b", emptyList()))
        val rnd = kotlin.random.Random(1)

        repeat(20) {
            val pick = org.greensidegaming.chalkboard.data.mealplan.pickSpin(recipes, setOf("peanut"), setOf("a"), rnd)
            assertEquals("b", pick!!.id)
        }
        val all = org.greensidegaming.chalkboard.data.mealplan.pickSpin(recipes, setOf("peanut"), setOf("a", "b"), rnd)
        assertTrue(all!!.id == "a" || all.id == "b")
        assertEquals(null, org.greensidegaming.chalkboard.data.mealplan.pickSpin(listOf(recipes[0]), setOf("peanut"), emptySet(), rnd))
    }

    @Test
    fun weekNavigationChangesWeekStart()= runTest(dispatcher) {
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
