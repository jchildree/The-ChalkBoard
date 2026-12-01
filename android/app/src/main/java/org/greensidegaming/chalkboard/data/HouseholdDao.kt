package org.greensidegaming.chalkboard.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HouseholdDao {
    @Query("SELECT * FROM households")
    fun observeAll(): Flow<List<Household>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(household: Household)
}
