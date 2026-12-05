package org.greensidegaming.chalkboard.data.projects

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "project_supply_items")
data class ProjectSupplyItem(
    @PrimaryKey val id: String,
    val projectId: String,
    val name: String,
    val quantity: Int,
    val groceryItemId: String? = null,
    val priceCents: Int? = null,
    val updatedTs: Long,
    val deleted: Boolean,
    val rowVersion: Long,
)

@Dao
interface ProjectSupplyItemDao {
    @Query("SELECT * FROM project_supply_items WHERE deleted = 0 ORDER BY name")
    fun observeAll(): Flow<List<ProjectSupplyItem>>

    @Query("SELECT * FROM project_supply_items WHERE deleted = 0 AND projectId = :projectId ORDER BY name")
    fun observeForProject(projectId: String): Flow<List<ProjectSupplyItem>>

    @Query("SELECT * FROM project_supply_items WHERE id = :id")
    suspend fun findById(id: String): ProjectSupplyItem?

    @Query("SELECT * FROM project_supply_items")
    suspend fun getAll(): List<ProjectSupplyItem>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ProjectSupplyItem)
}
