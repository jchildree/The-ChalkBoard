package org.greensidegaming.chalkboard.data.projects

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

const val PROJECT_ENTITY_PROJECT = "project"
const val PROJECT_ENTITY_STEP = "step"
const val PROJECT_ENTITY_SUPPLY = "supply"

@Entity(tableName = "project_pending_mutations", primaryKeys = ["entityType", "entityId"])
data class ProjectPendingMutationEntity(
    val entityType: String,
    val entityId: String,
)

@Dao
interface ProjectPendingMutationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(mutation: ProjectPendingMutationEntity)

    @Query("SELECT * FROM project_pending_mutations")
    suspend fun pending(): List<ProjectPendingMutationEntity>

    @Query("DELETE FROM project_pending_mutations WHERE entityType = :entityType AND entityId = :entityId")
    suspend fun clear(entityType: String, entityId: String)

    @Query("DELETE FROM project_pending_mutations")
    suspend fun clearAll()
}
