package org.greensidegaming.chalkboard.data.shopping

import org.greensidegaming.chalkboard.data.inbox.PantryDao
import org.greensidegaming.chalkboard.data.mealplan.MealPlanEntryDao
import org.greensidegaming.chalkboard.data.mealplan.customMealName
import org.greensidegaming.chalkboard.data.remote.ChalkboardApi
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.ZoneOffset

class ShoppingRepository(
    private val api: ChalkboardApi,
    private val mealPlanEntryDao: MealPlanEntryDao,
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

    /**
     * Recipe ids planned in the meal plan from the start day to the end day, both included.
     * The date picker hands back midnight UTC of the chosen day, so the day is read in UTC.
     * A recipe planned twice appears twice, so its amounts are counted twice. Custom meals
     * (a name with no recipe) have nothing to shop for and are skipped.
     */
    suspend fun recipeIdsInRange(startUtcMs: Long, endUtcMs: Long): List<String> {
        val start = Instant.ofEpochMilli(startUtcMs).atZone(ZoneOffset.UTC).toLocalDate()
        val end = Instant.ofEpochMilli(endUtcMs).atZone(ZoneOffset.UTC).toLocalDate()
        if (start.isAfter(end)) return emptyList()
        return mealPlanEntryDao.getRange(start.toString(), end.toString())
            .filter { customMealName(it.recipeId) == null }
            .sortedWith(compareBy({ it.plannedDate }, { it.mealType }))
            .map { it.recipeId }
    }

    suspend fun pantryNames(): List<String> = pantryDao.observeAll().first().map { it.name }
}

class ShoppingException(message: String) : Exception(message)
