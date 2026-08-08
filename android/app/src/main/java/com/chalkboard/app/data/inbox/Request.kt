package com.chalkboard.app.data.inbox

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

enum class RequestStatus { PENDING, APPROVED, DECLINED }

@Entity(tableName = "kid_requests")
data class RequestEntity(
    @PrimaryKey val id: String,
    val text: String,
    val requestedBy: String,
    val status: RequestStatus,
    val createdAt: Long,
)

@Dao
interface RequestDao {
    @Query("SELECT * FROM kid_requests WHERE status = :status ORDER BY createdAt DESC")
    fun observeByStatus(status: RequestStatus): Flow<List<RequestEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(request: RequestEntity)
}
