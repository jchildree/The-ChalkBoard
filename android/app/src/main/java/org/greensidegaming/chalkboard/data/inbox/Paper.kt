package org.greensidegaming.chalkboard.data.inbox

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

enum class PaperKind { RECEIPT, DOCUMENT }

enum class PaperStatus { DRAFT, CONFIRMED }

@Entity(tableName = "paper_pile")
data class PaperEntity(
    @PrimaryKey val id: String,
    val kind: PaperKind,
    val status: PaperStatus,
    val title: String,
    val capturedAt: Long,
    val updatedTs: Long = 0,
    val deleted: Boolean = false,
    val rowVersion: Long = 0,
    val description: String = "",
    // JSON array of Attachment.
    val files: String = "[]",
)

@Dao
interface PaperDao {
    @Query("SELECT * FROM paper_pile WHERE deleted = 0 ORDER BY capturedAt DESC")
    fun observeAll(): Flow<List<PaperEntity>>

    @Query("SELECT * FROM paper_pile WHERE status = :status AND deleted = 0 ORDER BY capturedAt DESC")
    fun observeByStatus(status: PaperStatus): Flow<List<PaperEntity>>

    @Query("SELECT * FROM paper_pile WHERE id = :id")
    suspend fun findById(id: String): PaperEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(paper: PaperEntity)
}
