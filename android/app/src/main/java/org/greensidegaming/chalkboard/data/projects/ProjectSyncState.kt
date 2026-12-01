package org.greensidegaming.chalkboard.data.projects

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

@Entity(tableName = "projects_sync_state")
data class ProjectSyncState(
    @PrimaryKey val id: Int = SINGLE_ROW,
    val cursor: Long,
) {
    companion object {
        const val SINGLE_ROW = 0
    }
}

@Dao
interface ProjectSyncStateDao {
    @Query("SELECT cursor FROM projects_sync_state WHERE id = 0")
    suspend fun cursor(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(state: ProjectSyncState)

    @Query("DELETE FROM projects_sync_state")
    suspend fun clear()
}
