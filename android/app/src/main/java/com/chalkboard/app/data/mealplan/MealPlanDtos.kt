package com.chalkboard.app.data.mealplan

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MealPlanEntryDto(
    @SerialName("id") val id: String,
    @SerialName("recipeId") val recipeId: String,
    @SerialName("plannedDate") val plannedDate: String,
    @SerialName("mealType") val mealType: String,
    @SerialName("servings") val servings: Int,
    @SerialName("updatedTs") val updatedTs: Long,
    @SerialName("deleted") val deleted: Boolean,
    @SerialName("rowVersion") val rowVersion: Long,
)

@Serializable
data class MealPlanSyncRequest(
    @SerialName("since") val since: Long,
    @SerialName("mutations") val mutations: List<MealPlanEntryDto>,
)

@Serializable
data class MealPlanSyncResponse(
    @SerialName("cursor") val cursor: Long,
    @SerialName("entries") val entries: List<MealPlanEntryDto>,
)

@Serializable
data class MealPlanShoppingListRequest(
    @SerialName("startDate") val startDate: String,
    @SerialName("endDate") val endDate: String,
)

@Entity(tableName = "meal_plan_sync_state")
data class MealPlanSyncState(
    @PrimaryKey val id: Int = 0,
    val cursor: Long,
)

@Dao
interface MealPlanSyncStateDao {
    @Query("SELECT cursor FROM meal_plan_sync_state WHERE id = 0")
    suspend fun cursor(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(state: MealPlanSyncState)

    @Query("DELETE FROM meal_plan_sync_state")
    suspend fun clear()
}
