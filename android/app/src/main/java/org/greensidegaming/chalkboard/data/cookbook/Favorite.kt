package org.greensidegaming.chalkboard.data.cookbook

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** This person's heart on a recipe. An un-heart stays as favorite = false so it can sync. */
@Entity(tableName = "recipe_favorites")
data class Favorite(
    @PrimaryKey val recipeId: String,
    val favorite: Boolean,
    val updatedTs: Long,
    val pending: Boolean,
)

@Serializable
data class FavoriteDto(
    @SerialName("recipe_id") val recipeId: String,
    val favorite: Boolean,
    @SerialName("updated_ts") val updatedTs: Long,
)

@Serializable
data class FavoritesDto(val favorites: List<FavoriteDto>)

/** The server rows to store: all but those the phone has since changed again. */
internal fun serverWins(local: List<Favorite>, remote: List<FavoriteDto>): List<Favorite> {
    val mine = local.associateBy { it.recipeId }
    return remote
        .filter { r -> mine[r.recipeId].let { it == null || r.updatedTs >= it.updatedTs } }
        .map { Favorite(it.recipeId, it.favorite, it.updatedTs, pending = false) }
}

@Dao
interface FavoriteDao {
    @Query("SELECT recipeId FROM recipe_favorites WHERE favorite = 1")
    fun observeIds(): Flow<List<String>>

    @Query("SELECT * FROM recipe_favorites")
    suspend fun getAll(): List<Favorite>

    @Query("SELECT * FROM recipe_favorites WHERE recipeId = :recipeId")
    suspend fun find(recipeId: String): Favorite?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rows: List<Favorite>)
}
