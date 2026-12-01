package org.greensidegaming.chalkboard.data.inbox

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.EncodeDefault
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Entity(tableName = "document_pending_mutations")
data class DocumentPendingMutationEntity(
    @PrimaryKey val documentId: String,
)

@Dao
interface DocumentPendingMutationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(mutation: DocumentPendingMutationEntity)

    @Query("SELECT documentId FROM document_pending_mutations")
    suspend fun pendingIds(): List<String>

    @Query("DELETE FROM document_pending_mutations WHERE documentId = :id")
    suspend fun clear(id: String)

    @Query("DELETE FROM document_pending_mutations")
    suspend fun clearAll()
}

@Entity(tableName = "documents_sync_state")
data class DocumentSyncState(
    @PrimaryKey val id: Int = SINGLE_ROW,
    val cursor: Long,
) {
    companion object {
        const val SINGLE_ROW = 0
    }
}

@Dao
interface DocumentSyncStateDao {
    @Query("SELECT cursor FROM documents_sync_state WHERE id = 0")
    suspend fun cursor(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(state: DocumentSyncState)

    @Query("DELETE FROM documents_sync_state")
    suspend fun clear()
}

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class DocumentDto(
    @SerialName("id") val id: String,
    @SerialName("kind") val kind: String,
    @SerialName("status") val status: String,
    @SerialName("title") val title: String,
    @SerialName("captured_at") val capturedAt: Long,
    @SerialName("updated_ts") val updatedTs: Long,
    @SerialName("deleted") val deleted: Boolean,
    @SerialName("row_version") val rowVersion: Long,
    // Always sent: the server reads an omitted field as "keep what is stored".
    @EncodeDefault @SerialName("description") val description: String = "",
    @EncodeDefault @SerialName("files") val files: String = "[]",
)

@Serializable
data class DocumentSyncRequest(
    @SerialName("since") val since: Long,
    @SerialName("mutations") val mutations: List<DocumentDto>,
)

@Serializable
data class DocumentSyncResponse(
    @SerialName("cursor") val cursor: Long,
    @SerialName("documents") val documents: List<DocumentDto>,
)

fun PaperEntity.toDto() = DocumentDto(
    id = id,
    kind = kind.name.lowercase(),
    status = status.name.lowercase(),
    title = title,
    capturedAt = capturedAt,
    updatedTs = updatedTs,
    deleted = deleted,
    rowVersion = rowVersion,
    description = description,
    files = files,
)

fun DocumentDto.toEntity() = PaperEntity(
    id = id,
    kind = PaperKind.entries.firstOrNull { it.name.equals(kind, ignoreCase = true) } ?: PaperKind.DOCUMENT,
    status = PaperStatus.entries.firstOrNull { it.name.equals(status, ignoreCase = true) } ?: PaperStatus.DRAFT,
    title = title,
    capturedAt = capturedAt,
    updatedTs = updatedTs,
    deleted = deleted,
    rowVersion = rowVersion,
    description = description,
    files = files,
)

/** Row to store for an incoming server document, or null to keep the local row (local is newer or equal). */
fun mergeIncomingDocument(local: PaperEntity?, incoming: DocumentDto): PaperEntity? =
    if (local == null || incoming.updatedTs > local.updatedTs) incoming.toEntity() else null

/** True once the server copy has caught up with the local edit, so the pending entry can be dropped. */
fun documentSettled(local: PaperEntity, server: DocumentDto): Boolean = server.updatedTs >= local.updatedTs
