package org.greensidegaming.chalkboard.data.mealplan

import org.greensidegaming.chalkboard.data.sync.pushInBatches
import org.greensidegaming.chalkboard.data.cookbook.RecipeEntity
import org.greensidegaming.chalkboard.data.remote.ChalkboardApi
import org.greensidegaming.chalkboard.data.shopping.AggregateRequest
import org.greensidegaming.chalkboard.data.shopping.AggregateResponse
import org.greensidegaming.chalkboard.data.shopping.InlineSource
import org.greensidegaming.chalkboard.ui.cookbook.recipeServings
import kotlinx.coroutines.flow.Flow

class MealPlanRepository(
    private val api: ChalkboardApi,
    private val entryDao: MealPlanEntryDao,
    private val syncStateDao: MealPlanSyncStateDao,
    private val onLocalMutation: () -> Unit = {},
) {
    fun observeAll(): Flow<List<MealPlanEntry>> = entryDao.observeAll()

    // Puts a meal in a slot, replacing whatever the slot held so entries never
    // stack up behind the one the grid shows.
    suspend fun upsertLocal(entry: MealPlanEntry) {
        entryDao.getRange(entry.plannedDate, entry.plannedDate)
            .filter { it.mealType == entry.mealType && it.id != entry.id }
            .forEach { tombstone(it) }
        entryDao.upsert(entry)
        onLocalMutation()
    }

    // A spin or pin changes tonight's dinner, so a planned one has to follow it.
    suspend fun replacePlannedDinner(date: String, recipeId: String) {
        val planned = entryDao.getRange(date, date).firstOrNull { it.mealType == "dinner" } ?: return
        entryDao.upsert(planned.copy(recipeId = recipeId, updatedTs = System.currentTimeMillis(), rowVersion = 0L))
        onLocalMutation()
    }

    // Soft delete so the removal syncs; a hard delete would let the server copy
    // come back on the next pull.
    suspend fun deleteLocal(id: String) {
        val entry = entryDao.getAll().firstOrNull { it.id == id } ?: return
        tombstone(entry)
        onLocalMutation()
    }

    suspend fun clearRange(startDate: String, endDate: String) {
        val entries = entryDao.getRange(startDate, endDate)
        if (entries.isEmpty()) return
        entries.forEach { tombstone(it) }
        onLocalMutation()
    }

    private suspend fun tombstone(entry: MealPlanEntry) {
        entryDao.upsert(
            entry.copy(deleted = true, updatedTs = System.currentTimeMillis(), rowVersion = 0L),
        )
    }

    // On logout, for the same reason as the shopping list.
    suspend fun clearLocal() {
        entryDao.deleteAll()
        syncStateDao.clear()
    }

    suspend fun sync() {
        val cursor = syncStateDao.cursor() ?: 0L
        val pending = entryDao.getAll()
            .filter { it.rowVersion == 0L }
            .map { it.toDto() }

        val response = pushInBatches(pending) { api.syncMealPlan(MealPlanSyncRequest(since = cursor, mutations = it)) }
        val body = response.body()
        if (!response.isSuccessful || body == null) return

        body.entries.forEach { dto -> entryDao.upsert(dto.toEntity()) }
        syncStateDao.save(MealPlanSyncState(cursor = body.cursor))
    }

    // Built from local recipes: seeded recipes are not on the server, so a
    // server-side join would miss them. Each meal is scaled to its planned servings.
    suspend fun shoppingList(
        startDate: String,
        endDate: String,
        recipes: List<RecipeEntity>,
    ): AggregateResponse {
        val byId = recipes.associateBy { it.id }
        val sources = entryDao.getRange(startDate, endDate).mapNotNull { entry ->
            val recipe = byId[entry.recipeId]?.takeIf { it.cookSource.isNotBlank() }
                ?: return@mapNotNull null
            val base = recipeServings(recipe)
            val scale = if (base > 0 && entry.servings > 0) entry.servings.toDouble() / base else 1.0
            InlineSource(cookSource = recipe.cookSource, scale = scale)
        }
        if (sources.isEmpty()) return AggregateResponse(aisles = emptyList(), ungrouped = emptyList())

        val response = api.aggregateShopping(
            AggregateRequest(recipeIds = emptyList(), inline = sources),
        )
        val body = response.body()
        if (!response.isSuccessful || body == null) {
            throw MealPlanException("shopping-list failed: ${response.code()}")
        }
        return body
    }
}

class MealPlanException(message: String) : Exception(message)

private fun MealPlanEntry.toDto() = MealPlanEntryDto(
    id = id,
    recipeId = recipeId,
    plannedDate = plannedDate,
    mealType = mealType,
    servings = servings,
    updatedTs = updatedTs,
    deleted = deleted,
    rowVersion = rowVersion,
)

private fun MealPlanEntryDto.toEntity() = MealPlanEntry(
    id = id,
    recipeId = recipeId,
    plannedDate = plannedDate,
    mealType = mealType,
    servings = servings,
    updatedTs = updatedTs,
    deleted = deleted,
    rowVersion = rowVersion,
)
