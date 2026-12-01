package org.greensidegaming.chalkboard.data.cookbook

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

@Entity(tableName = "recipes_sync_state")
data class RecipeSyncState(
    @PrimaryKey val id: Int = SINGLE_ROW,
    val cursor: Long,
) {
    companion object {
        const val SINGLE_ROW = 0
    }
}

@Dao
interface RecipeSyncStateDao {
    @Query("SELECT cursor FROM recipes_sync_state WHERE id = 0")
    suspend fun cursor(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(state: RecipeSyncState)

    @Query("DELETE FROM recipes_sync_state")
    suspend fun clear()
}
