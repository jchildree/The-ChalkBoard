package org.greensidegaming.chalkboard.data.projects

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "projects")
data class Project(
    @PrimaryKey val id: String,
    val name: String,
    val budgetSpentCents: Int,
    val budgetTotalCents: Int,
    val kind: String = "project",
    val startDate: String? = null,
    val endDate: String? = null,
    val status: String = "active",
    val updatedTs: Long,
    val deleted: Boolean,
    val rowVersion: Long,
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects WHERE deleted = 0 ORDER BY name")
    fun observeAll(): Flow<List<Project>>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun findById(id: String): Project?

    @Query("SELECT * FROM projects")
    suspend fun getAll(): List<Project>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: Project)
}
