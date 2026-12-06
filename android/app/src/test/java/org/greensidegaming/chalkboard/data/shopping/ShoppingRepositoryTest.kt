package org.greensidegaming.chalkboard.data.shopping

import org.greensidegaming.chalkboard.data.cookbook.pantryMatch
import org.greensidegaming.chalkboard.data.inbox.PantryDao
import org.greensidegaming.chalkboard.data.inbox.PantryItemEntity
import org.greensidegaming.chalkboard.data.mealplan.MealPlanEntry
import org.greensidegaming.chalkboard.data.mealplan.MealPlanEntryDao
import org.greensidegaming.chalkboard.data.remote.ChalkboardApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response

class ShoppingRepositoryTest {

    private val flourList = AggregateResponse(
        aisles = listOf(
            AisleDto(
                name = "Baking",
                items = listOf(
                    LineItemDto(name = "flour", quantity = 2.0, unit = "cups"),
                    LineItemDto(name = "vanilla extract", quantity = 1.0, unit = "tsp"),
                ),
            ),
        ),
        ungrouped = emptyList(),
    )

    @Test
    fun pantryFlagsFlourStruckThroughButNotOtherItems() = runBlocking {
        val repo = ShoppingRepository(
            api = FakeApi(flourList),
            mealPlanEntryDao = FakeMealPlanDao(emptyList()),
            pantryDao = FakePantryDao(listOf("flour")),
        )

        val result = repo.aggregate(listOf("r1"), scale = 1.0)
        val pantry = repo.pantryNames()
        val names = result.aisles.flatMap { it.items }.map { it.name }
        val struck = pantryMatch(names, pantry)

        assertTrue("flour should be struck through", struck.contains("flour"))
        assertFalse("vanilla extract should not be struck through", struck.contains("vanilla extract"))
    }

    private fun utcMidnight(date: String): Long =
        java.time.LocalDate.parse(date).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun repoWith(vararg entries: MealPlanEntry) = ShoppingRepository(
        api = FakeApi(flourList),
        mealPlanEntryDao = FakeMealPlanDao(entries.toList()),
        pantryDao = FakePantryDao(emptyList()),
    )

    private fun entry(date: String, recipeId: String, mealType: String = "dinner") = MealPlanEntry(
        id = "$date-$mealType-$recipeId", recipeId = recipeId, plannedDate = date, mealType = mealType,
        servings = 4, updatedTs = 0L, deleted = false, rowVersion = 0L,
    )

    @Test
    fun rangeIncludesBothFirstAndLastDay() = runBlocking {
        val repo = repoWith(entry("2026-12-07", "a"), entry("2026-12-08", "b"), entry("2026-12-09", "c"), entry("2026-12-10", "d"))
        assertEquals(
            listOf("b", "c"),
            repo.recipeIdsInRange(utcMidnight("2026-12-08"), utcMidnight("2026-12-09")),
        )
    }

    @Test
    fun rangeKeepsRepeatedRecipesAndSkipsCustomMeals() = runBlocking {
        val repo = repoWith(
            entry("2026-12-07", "a"),
            entry("2026-12-08", "custom:Takeout"),
            entry("2026-12-09", "a"),
        )
        assertEquals(
            listOf("a", "a"),
            repo.recipeIdsInRange(utcMidnight("2026-12-07"), utcMidnight("2026-12-09")),
        )
    }

    @Test
    fun rangeIsEmptyWhenNothingPlannedOrEndBeforeStart() = runBlocking {
        val repo = repoWith(entry("2026-12-07", "a"))
        assertEquals(emptyList<String>(), repo.recipeIdsInRange(utcMidnight("2026-12-20"), utcMidnight("2026-12-21")))
        assertEquals(emptyList<String>(), repo.recipeIdsInRange(utcMidnight("2026-12-09"), utcMidnight("2026-12-07")))
    }
}

private class FakeMealPlanDao(private val entries: List<MealPlanEntry>) : MealPlanEntryDao {
    override fun observeAll(): Flow<List<MealPlanEntry>> = flowOf(entries)
    override suspend fun getRange(start: String, end: String): List<MealPlanEntry> =
        entries.filter { !it.deleted && it.plannedDate >= start && it.plannedDate <= end }
    override suspend fun getAll(): List<MealPlanEntry> = entries
    override suspend fun upsert(entry: MealPlanEntry) {}
    override suspend fun upsertAll(entries: List<MealPlanEntry>) {}
    override suspend fun delete(id: String) {}
    override suspend fun deleteAll() {}
}

private class FakeApi(private val aggregate: AggregateResponse) : ChalkboardApi by noopApi() {
    override suspend fun aggregateShopping(request: AggregateRequest): Response<AggregateResponse> =
        Response.success(aggregate)
}

private fun noopApi(): ChalkboardApi = java.lang.reflect.Proxy.newProxyInstance(
    ChalkboardApi::class.java.classLoader,
    arrayOf(ChalkboardApi::class.java),
) { _, method, _ ->
    throw UnsupportedOperationException("noopApi: ${method.name}")
} as ChalkboardApi

private class FakePantryDao(private val names: List<String>) : PantryDao {
    override fun observeAll(): Flow<List<PantryItemEntity>> = flowOf(
        names.mapIndexed { i, n ->
            PantryItemEntity(id = "p$i", name = n, category = "", quantity = 1, updatedAt = 0L)
        },
    )
    override suspend fun upsert(item: PantryItemEntity) {}
    override suspend fun delete(id: String) {}
    override suspend fun save(item: PantryItemEntity) {}
    override suspend fun markDeleted(id: String, now: Long) {}
    override suspend fun get(id: String): PantryItemEntity? = null
    override suspend fun getPending(): List<PantryItemEntity> = emptyList()
    override fun observePendingCount(): Flow<Int> = flowOf(0)
    override suspend fun cursor(): Long? = null
    override suspend fun saveState(state: org.greensidegaming.chalkboard.data.inbox.PantrySyncState) {}
    override suspend fun clearItems() {}
    override suspend fun clearState() {}
}
