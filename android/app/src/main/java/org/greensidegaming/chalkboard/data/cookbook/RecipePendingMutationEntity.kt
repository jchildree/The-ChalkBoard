package org.greensidegaming.chalkboard.data.cookbook

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

@Entity(tableName = "recipe_pending_mutations")
data class RecipePendingMutationEntity(
    @PrimaryKey val recipeId: String,
)

@Dao
interface RecipePendingMutationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(mutation: RecipePendingMutationEntity)

    @Query("SELECT recipeId FROM recipe_pending_mutations")
    suspend fun pendingIds(): List<String>

    @Query("DELETE FROM recipe_pending_mutations WHERE recipeId = :id")
    suspend fun clear(id: String)

    @Query("DELETE FROM recipe_pending_mutations")
    suspend fun clearAll()
}
