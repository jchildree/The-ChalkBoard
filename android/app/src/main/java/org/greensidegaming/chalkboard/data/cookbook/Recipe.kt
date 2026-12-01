package org.greensidegaming.chalkboard.data.cookbook

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val minutes: Int,
    val ingredients: List<String>,
    val steps: List<String>,
    val allergens: List<String>,
    val cuisine: String,
    val protein: String,
    val cookSource: String = "",
    val parsed: ParsedRecipeDto? = null,
    val isCommunity: Boolean = false,
    val imageUrl: String = "",
    val updatedTs: Long,
    val deleted: Boolean,
    val rowVersion: Long,
)

@Dao
interface RecipeDao {
    @Query("SELECT * FROM recipes WHERE deleted = 0 ORDER BY title")
    fun observeAll(): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipes WHERE id = :id")
    suspend fun findById(id: String): RecipeEntity?

    @Query("SELECT * FROM recipes")
    suspend fun getAll(): List<RecipeEntity>

    @Query("SELECT COUNT(*) FROM recipes")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(recipe: RecipeEntity)
}
