package com.chalkboard.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.chalkboard.app.data.sync.ItemDao
import com.chalkboard.app.data.sync.ItemEntity
import com.chalkboard.app.data.sync.PendingMutationDao
import com.chalkboard.app.data.sync.PendingMutationEntity
import com.chalkboard.app.data.sync.SyncState
import com.chalkboard.app.data.sync.SyncStateDao

@Database(
    entities = [
        Household::class,
        ItemEntity::class,
        PendingMutationEntity::class,
        SyncState::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class ChalkboardDatabase : RoomDatabase() {
    abstract fun householdDao(): HouseholdDao
    abstract fun itemDao(): ItemDao
    abstract fun pendingMutationDao(): PendingMutationDao
    abstract fun syncStateDao(): SyncStateDao

    companion object {
        @Volatile
        private var instance: ChalkboardDatabase? = null

        fun get(context: Context): ChalkboardDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ChalkboardDatabase::class.java,
                    "chalkboard.db",
                )
                    // Pre-release app: no migration path maintained yet. Drop and
                    // recreate on schema bump; local data is disposable pre-launch.
                    .fallbackToDestructiveMigration()
                    .build().also { instance = it }
            }
    }
}
