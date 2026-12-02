package org.greensidegaming.chalkboard.data.shopping

import org.greensidegaming.chalkboard.data.calendar.CalendarEvent
import org.greensidegaming.chalkboard.data.calendar.CalendarEventDao
import org.greensidegaming.chalkboard.data.cookbook.DinnerPin
import org.greensidegaming.chalkboard.data.cookbook.DinnerPinDao
import org.greensidegaming.chalkboard.data.cookbook.pantryMatch
import org.greensidegaming.chalkboard.data.inbox.PantryDao
import org.greensidegaming.chalkboard.data.inbox.PantryItemEntity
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
            calendarEventDao = FakeCalendarDao(emptyList()),
            dinnerPinDao = FakeDinnerPinDao(null),
            pantryDao = FakePantryDao(listOf("flour")),
        )

        val result = repo.aggregate(listOf("r1"), scale = 1.0)
        val pantry = repo.pantryNames()
        val names = result.aisles.flatMap { it.items }.map { it.name }
        val struck = pantryMatch(names, pantry)

        assertTrue("flour should be struck through", struck.contains("flour"))
        assertFalse("vanilla extract should not be struck through", struck.contains("vanilla extract"))
    }

    @Test
    fun recipeIdsInRangeReturnsPinnedWhenEventInRange() = runBlocking {
        val event = event(id = "e1", startsAt = 150L, endsAt = 250L)
        val repo = ShoppingRepository(
            api = FakeApi(flourList),
            calendarEventDao = FakeCalendarDao(listOf(event)),
            dinnerPinDao = FakeDinnerPinDao("pinned-recipe"),
            pantryDao = FakePantryDao(emptyList()),
        )

        assertEquals(listOf("pinned-recipe"), repo.recipeIdsInRange(100L, 200L))
    }

    @Test
    fun recipeIdsInRangeEmptyWhenEventOutsideRange() = runBlocking {
        val event = event(id = "e1", startsAt = 500L, endsAt = 600L)
        val repo = ShoppingRepository(
            api = FakeApi(flourList),
            calendarEventDao = FakeCalendarDao(listOf(event)),
            dinnerPinDao = FakeDinnerPinDao("pinned-recipe"),
            pantryDao = FakePantryDao(emptyList()),
        )

        assertEquals(emptyList<String>(), repo.recipeIdsInRange(100L, 200L))
    }

    private fun event(id: String, startsAt: Long, endsAt: Long) = CalendarEvent(
        id = id,
        title = "Dinner",
        titleTs = 0L,
        startsAt = startsAt,
        startsAtTs = 0L,
        endsAt = endsAt,
        endsAtTs = 0L,
        priority = 0,
        priorityTs = 0L,
        kind = "meal",
        kindTs = 0L,
        isAppointment = false,
        isAppointmentTs = 0L,
        provider = "native",
        providerTs = 0L,
        driver = "",
        driverTs = 0L,
        prepNotes = "",
        prepNotesTs = 0L,
        autoShifted = false,
        autoShiftedTs = 0L,
        deleted = false,
        deletedTs = 0L,
        rowVersion = 0L,
    )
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

private class FakeCalendarDao(private val events: List<CalendarEvent>) : CalendarEventDao {
    override fun observeAll(): Flow<List<CalendarEvent>> = flowOf(events)
    override fun observeRange(start: Long, end: Long): Flow<List<CalendarEvent>> = flowOf(events)
    override suspend fun findById(id: String): CalendarEvent? = events.firstOrNull { it.id == id }
    override suspend fun getAll(): List<CalendarEvent> = events
    override suspend fun upsert(event: CalendarEvent) {}
    override suspend fun upsertAll(events: List<CalendarEvent>) {}
    override suspend fun deleteDeviceExcept(keep: List<String>) {}
}

private class FakeDinnerPinDao(private val recipeId: String?) : DinnerPinDao {
    override fun observe(): Flow<DinnerPin?> =
        flowOf(recipeId?.let { DinnerPin(recipeId = it) })
    override suspend fun set(pin: DinnerPin) {}
    override suspend fun clear() {}
}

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
