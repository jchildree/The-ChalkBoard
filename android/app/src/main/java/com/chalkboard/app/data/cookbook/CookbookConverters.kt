package com.chalkboard.app.data.cookbook

import androidx.room.TypeConverter

class CookbookConverters {
    @TypeConverter
    fun stringListToString(value: List<String>): String =
        value.joinToString("\n")

    @TypeConverter
    fun stringToStringList(value: String): List<String> =
        if (value.isEmpty()) emptyList() else value.split("\n")
}
