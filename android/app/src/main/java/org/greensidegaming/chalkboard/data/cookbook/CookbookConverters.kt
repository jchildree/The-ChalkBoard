package org.greensidegaming.chalkboard.data.cookbook

import androidx.room.TypeConverter
import kotlinx.serialization.json.Json

private val cookbookJson = Json { ignoreUnknownKeys = true }

class CookbookConverters {
    @TypeConverter
    fun stringListToString(value: List<String>): String =
        value.joinToString("\n")

    @TypeConverter
    fun stringToStringList(value: String): List<String> =
        if (value.isEmpty()) emptyList() else value.split("\n")

    @TypeConverter
    fun parsedRecipeToString(value: ParsedRecipeDto?): String =
        if (value == null) "" else cookbookJson.encodeToString(ParsedRecipeDto.serializer(), value)

    @TypeConverter
    fun stringToParsedRecipe(value: String): ParsedRecipeDto? =
        if (value.isEmpty()) null else cookbookJson.decodeFromString(ParsedRecipeDto.serializer(), value)
}
