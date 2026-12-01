package org.greensidegaming.chalkboard.data.shopping

import org.greensidegaming.chalkboard.data.calendar.CalendarEventDao
import org.greensidegaming.chalkboard.data.cookbook.DinnerPinDao
import org.greensidegaming.chalkboard.data.inbox.PantryDao
import org.greensidegaming.chalkboard.data.remote.ChalkboardApi
import kotlinx.coroutines.flow.first

class ShoppingRepository(
    private val api: ChalkboardApi,
    private val calendarEventDao: CalendarEventDao,
    private val dinnerPinDao: DinnerPinDao,
    private val pantryDao: PantryDao,
) {

    // Sends cook text inline: seeded recipes carry non-UUID ids and never reach
    // the server, so id lookups there fail.
    suspend fun aggregate(cookSources: List<String>, scale: Double): AggregateResponse {
        val response = api.aggregateShopping(
            AggregateRequest(
                recipeIds = emptyList(),
                inline = cookSources.map { InlineSource(cookSource = it) },
                scale = scale,
            ),
        )
        val body = response.body()
        if (!response.isSuccessful || body == null) {
            throw ShoppingException("Aggregate failed: ${response.code()}")
        }
        return body
    }

    // CalendarEvent carries no recipe id link, so a real date-range recipe feed is
    // not possible. Range mode falls back to the single pinned dinner recipe if its
    // pin timestamp is unavailable; here we return the pinned recipe when the range
    // is non-empty. See ShoppingViewModel for the user-facing limitation note.
    suspend fun recipeIdsInRange(startTs: Long, endTs: Long): List<String> {
        if (startTs > endTs) return emptyList()
        val eventsInRange = calendarEventDao.getAll().filter { event ->
            !event.deleted && event.startsAt < endTs && event.endsAt > startTs
        }
        if (eventsInRange.isEmpty()) return emptyList()
        val pinnedId = dinnerPinDao.observe().first()?.recipeId ?: return emptyList()
        return listOf(pinnedId)
    }

    suspend fun pantryNames(): List<String> = pantryDao.observeAll().first().map { it.name }
}

class ShoppingException(message: String) : Exception(message)
