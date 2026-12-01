package org.greensidegaming.chalkboard.data.cookbook

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "dinner_pin")
data class DinnerPin(
    @PrimaryKey val id: Int = SINGLE_ROW,
    val recipeId: String,
) {
    companion object {
        const val SINGLE_ROW = 0
    }
}

@Dao
interface DinnerPinDao {
    @Query("SELECT * FROM dinner_pin WHERE id = 0")
    fun observe(): Flow<DinnerPin?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun set(pin: DinnerPin)

    @Query("DELETE FROM dinner_pin WHERE id = 0")
    suspend fun clear()
}
