package org.greensidegaming.chalkboard.data.projects

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "project_steps")
data class ProjectStep(
    @PrimaryKey val id: String,
    val projectId: String,
    val name: String,
    val note: String,
    val done: Boolean,
    val orderIdx: Int,
    val updatedTs: Long,
    val deleted: Boolean,
    val rowVersion: Long,
)

@Dao
interface ProjectStepDao {
    @Query("SELECT * FROM project_steps WHERE deleted = 0 ORDER BY orderIdx")
    fun observeAll(): Flow<List<ProjectStep>>

    @Query("SELECT * FROM project_steps WHERE deleted = 0 AND projectId = :projectId ORDER BY orderIdx")
    fun observeForProject(projectId: String): Flow<List<ProjectStep>>

    @Query("SELECT * FROM project_steps WHERE id = :id")
    suspend fun findById(id: String): ProjectStep?

    @Query("SELECT * FROM project_steps")
    suspend fun getAll(): List<ProjectStep>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(step: ProjectStep)
}
