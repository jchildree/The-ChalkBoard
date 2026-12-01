package org.greensidegaming.chalkboard.data.tasks

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val name: String,
    val note: String,
    val tag: String,
    val done: Boolean,
    val createdAt: Long,
    val updatedTs: Long = 0,
    val deleted: Boolean = false,
    val rowVersion: Long = 0,
    // Set on chores only; days != 0 is what makes a task a chore. See Chores.kt.
    val assigneeId: String = "",
    val assigneeName: String = "",
    val days: Int = 0,
    val doneDays: String = "",
)

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks WHERE deleted = 0 AND days = 0 ORDER BY done, createdAt DESC")
    fun observeAll(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE deleted = 0 AND days != 0 ORDER BY assigneeName, name")
    fun observeChores(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun findById(id: String): TaskEntity?

    @Query("SELECT * FROM tasks WHERE done = 1 AND deleted = 0 AND days = 0")
    suspend fun doneTasks(): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: TaskEntity)
}
