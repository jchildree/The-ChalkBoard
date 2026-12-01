package org.greensidegaming.chalkboard.data.shopping

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Entity(tableName = "shopping_list_items")
data class ShoppingListItem(
    @PrimaryKey val id: String,
    val name: String,
    val quantity: String,
    val aisle: String,
    val checked: Boolean,
    val updatedTs: Long,
    val deleted: Boolean,
    val rowVersion: Long,
)

@Entity(tableName = "shopping_list_sync_state")
data class ShoppingListSyncState(
    @PrimaryKey val id: Int = 0,
    val cursor: Long,
)

@Dao
interface ShoppingListDao {
    @Query("SELECT * FROM shopping_list_items WHERE deleted = 0 ORDER BY checked, aisle, name COLLATE NOCASE")
    fun observeLive(): Flow<List<ShoppingListItem>>

    @Query("SELECT * FROM shopping_list_items WHERE deleted = 0")
    suspend fun getLive(): List<ShoppingListItem>

    @Query("SELECT * FROM shopping_list_items WHERE rowVersion = 0")
    suspend fun getPending(): List<ShoppingListItem>

    @Query("SELECT * FROM shopping_list_items WHERE id = :id")
    suspend fun get(id: String): ShoppingListItem?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ShoppingListItem)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<ShoppingListItem>)

    @Query("SELECT cursor FROM shopping_list_sync_state WHERE id = 0")
    suspend fun cursor(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveState(state: ShoppingListSyncState)

    @Query("DELETE FROM shopping_list_items")
    suspend fun clearItems()

    @Query("DELETE FROM shopping_list_sync_state")
    suspend fun clearState()
}

@Serializable
data class ShoppingListItemDto(
    @SerialName("id") val id: String,
    @SerialName("name") val name: String,
    @SerialName("quantity") val quantity: String,
    @SerialName("aisle") val aisle: String,
    @SerialName("checked") val checked: Boolean,
    @SerialName("updatedTs") val updatedTs: Long,
    @SerialName("deleted") val deleted: Boolean,
    @SerialName("rowVersion") val rowVersion: Long = 0,
)

@Serializable
data class ShoppingListSyncRequest(
    @SerialName("since") val since: Long,
    @SerialName("mutations") val mutations: List<ShoppingListItemDto>,
)

@Serializable
data class ShoppingListSyncResponse(
    @SerialName("cursor") val cursor: Long,
    @SerialName("items") val items: List<ShoppingListItemDto>,
)
