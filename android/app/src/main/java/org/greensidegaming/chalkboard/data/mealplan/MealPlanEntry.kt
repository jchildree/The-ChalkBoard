package org.greensidegaming.chalkboard.data.mealplan

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

// A meal with no recipe keeps its name in recipeId behind this prefix, so no schema change is needed.
const val CUSTOM_MEAL_PREFIX = "custom:"

fun customMealName(recipeId: String): String? =
    if (recipeId.startsWith(CUSTOM_MEAL_PREFIX)) recipeId.removePrefix(CUSTOM_MEAL_PREFIX) else null

/** Today's planned dinner wins over the pin. */
fun tonightId(entries: List<MealPlanEntry>, today: String, pinnedId: String?): String? =
    entries.firstOrNull { !it.deleted && it.plannedDate == today && it.mealType == "dinner" }?.recipeId
        ?: pinnedId

@Entity(tableName = "meal_plan_entries")
data class MealPlanEntry(
    @PrimaryKey val id: String,
    val recipeId: String,
    val plannedDate: String,
    val mealType: String,
    val servings: Int,
    val updatedTs: Long,
    val deleted: Boolean,
    val rowVersion: Long,
)

@Dao
interface MealPlanEntryDao {
    @Query("SELECT * FROM meal_plan_entries WHERE deleted = 0 ORDER BY plannedDate, mealType")
    fun observeAll(): Flow<List<MealPlanEntry>>

    @Query("SELECT * FROM meal_plan_entries WHERE plannedDate >= :start AND plannedDate <= :end AND deleted = 0")
    suspend fun getRange(start: String, end: String): List<MealPlanEntry>

    @Query("SELECT * FROM meal_plan_entries")
    suspend fun getAll(): List<MealPlanEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: MealPlanEntry)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entries: List<MealPlanEntry>)

    @Query("DELETE FROM meal_plan_entries WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM meal_plan_entries")
    suspend fun deleteAll()
}
