package com.chalkboard.app.data.mealplan

import com.chalkboard.app.data.remote.ChalkboardApi
import com.chalkboard.app.data.shopping.AggregateResponse
import kotlinx.coroutines.flow.Flow

class MealPlanRepository(
    private val api: ChalkboardApi,
    private val entryDao: MealPlanEntryDao,
    private val syncStateDao: MealPlanSyncStateDao,
) {
    fun observeAll(): Flow<List<MealPlanEntry>> = entryDao.observeAll()

    suspend fun upsertLocal(entry: MealPlanEntry) {
        entryDao.upsert(entry)
    }

    suspend fun deleteLocal(id: String) {
        entryDao.delete(id)
    }

    suspend fun sync() {
        val cursor = syncStateDao.cursor() ?: 0L
        val pending = entryDao.getAll()
            .filter { it.rowVersion == 0L }
            .map { it.toDto() }

        val response = api.syncMealPlan(MealPlanSyncRequest(since = cursor, mutations = pending))
        val body = response.body()
        if (!response.isSuccessful || body == null) return

        body.entries.forEach { dto -> entryDao.upsert(dto.toEntity()) }
        syncStateDao.save(MealPlanSyncState(cursor = body.cursor))
    }

    suspend fun shoppingList(startDate: String, endDate: String): AggregateResponse {
        val response = api.mealPlanShoppingList(
            MealPlanShoppingListRequest(startDate = startDate, endDate = endDate),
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
