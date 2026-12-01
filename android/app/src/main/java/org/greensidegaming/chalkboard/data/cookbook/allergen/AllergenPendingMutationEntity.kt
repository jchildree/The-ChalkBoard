package org.greensidegaming.chalkboard.data.cookbook.allergen

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

@Entity(tableName = "allergen_pending_mutations")
data class AllergenPendingMutationEntity(
    @PrimaryKey val id: String = "allergens",
)

@Dao
interface AllergenPendingMutationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(mutation: AllergenPendingMutationEntity = AllergenPendingMutationEntity())

    @Query("SELECT COUNT(*) FROM allergen_pending_mutations")
    suspend fun hasPending(): Int

    @Query("DELETE FROM allergen_pending_mutations")
    suspend fun clearAll()
}
