package com.chalkboard.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [Household::class], version = 1, exportSchema = false)
abstract class ChalkboardDatabase : RoomDatabase() {
    abstract fun householdDao(): HouseholdDao

    companion object {
        @Volatile
        private var instance: ChalkboardDatabase? = null

        fun get(context: Context): ChalkboardDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ChalkboardDatabase::class.java,
                    "chalkboard.db",
                ).build().also { instance = it }
            }
    }
}
