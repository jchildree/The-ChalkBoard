package com.chalkboard.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.chalkboard.app.data.calendar.CalendarEvent
import com.chalkboard.app.data.calendar.CalendarEventDao
import com.chalkboard.app.data.calendar.CalendarPendingMutationDao
import com.chalkboard.app.data.calendar.CalendarPendingMutationEntity
import com.chalkboard.app.data.calendar.CalendarSyncState
import com.chalkboard.app.data.calendar.CalendarSyncStateDao
import com.chalkboard.app.data.cookbook.CookbookConverters
import com.chalkboard.app.data.cookbook.DinnerPin
import com.chalkboard.app.data.cookbook.DinnerPinDao
import com.chalkboard.app.data.cookbook.RecipeDao
import com.chalkboard.app.data.cookbook.RecipeEntity
import com.chalkboard.app.data.cookbook.RecipePendingMutationDao
import com.chalkboard.app.data.cookbook.RecipePendingMutationEntity
import com.chalkboard.app.data.cookbook.allergen.AllergenPendingMutationDao
import com.chalkboard.app.data.cookbook.allergen.AllergenPendingMutationEntity
import com.chalkboard.app.data.cookbook.RecipeSyncState
import com.chalkboard.app.data.cookbook.RecipeSyncStateDao
import com.chalkboard.app.data.health.HealthLogsSyncState
import com.chalkboard.app.data.health.HealthLogsSyncStateDao
import com.chalkboard.app.data.health.WalkEntry
import com.chalkboard.app.data.health.WalkEntryDao
import com.chalkboard.app.data.health.WalkPendingMutationDao
import com.chalkboard.app.data.health.WalkPendingMutationEntity
import com.chalkboard.app.data.health.WeightEntry
import com.chalkboard.app.data.health.WeightEntryDao
import com.chalkboard.app.data.health.WeightPendingMutationDao
import com.chalkboard.app.data.health.WeightPendingMutationEntity
import com.chalkboard.app.data.inbox.InboxConverters
import com.chalkboard.app.data.inbox.PantryDao
import com.chalkboard.app.data.inbox.PantryItemEntity
import com.chalkboard.app.data.inbox.DocumentPendingMutationDao
import com.chalkboard.app.data.inbox.DocumentPendingMutationEntity
import com.chalkboard.app.data.inbox.DocumentSyncState
import com.chalkboard.app.data.inbox.DocumentSyncStateDao
import com.chalkboard.app.data.inbox.PaperDao
import com.chalkboard.app.data.inbox.PaperEntity
import com.chalkboard.app.data.inbox.RequestDao
import com.chalkboard.app.data.inbox.RequestEntity
import com.chalkboard.app.data.inbox.RequestPendingMutationDao
import com.chalkboard.app.data.inbox.RequestPendingMutationEntity
import com.chalkboard.app.data.inbox.RequestSyncState
import com.chalkboard.app.data.inbox.RequestSyncStateDao
import com.chalkboard.app.data.projects.Project
import com.chalkboard.app.data.projects.ProjectDao
import com.chalkboard.app.data.projects.ProjectPendingMutationDao
import com.chalkboard.app.data.projects.ProjectPendingMutationEntity
import com.chalkboard.app.data.projects.ProjectStep
import com.chalkboard.app.data.projects.ProjectStepDao
import com.chalkboard.app.data.projects.ProjectSupplyItem
import com.chalkboard.app.data.projects.ProjectSupplyItemDao
import com.chalkboard.app.data.projects.ProjectSyncState
import com.chalkboard.app.data.projects.ProjectSyncStateDao
import com.chalkboard.app.data.sync.ItemDao
import com.chalkboard.app.data.sync.ItemEntity
import com.chalkboard.app.data.sync.PendingMutationDao
import com.chalkboard.app.data.sync.PendingMutationEntity
import com.chalkboard.app.data.sync.SyncState
import com.chalkboard.app.data.sync.SyncStateDao
import com.chalkboard.app.data.mealplan.MealPlanEntry
import com.chalkboard.app.data.mealplan.MealPlanEntryDao
import com.chalkboard.app.data.mealplan.MealPlanSyncState
import com.chalkboard.app.data.mealplan.MealPlanSyncStateDao
import com.chalkboard.app.data.shopping.ShoppingListDao
import com.chalkboard.app.data.shopping.ShoppingListItem
import com.chalkboard.app.data.shopping.ShoppingListSyncState
import com.chalkboard.app.data.health.WorkoutDao
import com.chalkboard.app.data.health.WorkoutEntry
import com.chalkboard.app.data.health.WorkoutSyncState
import com.chalkboard.app.data.tasks.TaskDao
import com.chalkboard.app.data.tasks.TaskEntity

@Database(
    entities = [
        Household::class,
        ItemEntity::class,
        PendingMutationEntity::class,
        SyncState::class,
        PantryItemEntity::class,
        com.chalkboard.app.data.inbox.PantrySyncState::class,
        PaperEntity::class,
        RequestEntity::class,
        RequestPendingMutationEntity::class,
        RequestSyncState::class,
        DocumentPendingMutationEntity::class,
        DocumentSyncState::class,
        RecipeEntity::class,
        RecipePendingMutationEntity::class,
        RecipeSyncState::class,
        DinnerPin::class,
        CalendarEvent::class,
        CalendarPendingMutationEntity::class,
        CalendarSyncState::class,
        TaskEntity::class,
        com.chalkboard.app.data.tasks.TaskPendingMutationEntity::class,
        com.chalkboard.app.data.tasks.TaskSyncState::class,
        WeightEntry::class,
        WalkEntry::class,
        WalkPendingMutationEntity::class,
        WeightPendingMutationEntity::class,
        HealthLogsSyncState::class,
        Project::class,
        ProjectStep::class,
        ProjectSupplyItem::class,
        ProjectPendingMutationEntity::class,
        ProjectSyncState::class,
        AllergenPendingMutationEntity::class,
        MealPlanEntry::class,
        MealPlanSyncState::class,
        ShoppingListItem::class,
        ShoppingListSyncState::class,
        WorkoutEntry::class,
        WorkoutSyncState::class,
    ],
    version = 27,
    exportSchema = false,
)
@TypeConverters(InboxConverters::class, CookbookConverters::class)
abstract class ChalkboardDatabase : RoomDatabase() {
    abstract fun householdDao(): HouseholdDao
    abstract fun itemDao(): ItemDao
    abstract fun pendingMutationDao(): PendingMutationDao
    abstract fun syncStateDao(): SyncStateDao
    abstract fun pantryDao(): PantryDao
    abstract fun paperDao(): PaperDao
    abstract fun requestDao(): RequestDao
    abstract fun requestPendingMutationDao(): RequestPendingMutationDao
    abstract fun requestSyncStateDao(): RequestSyncStateDao
    abstract fun documentPendingMutationDao(): DocumentPendingMutationDao
    abstract fun documentSyncStateDao(): DocumentSyncStateDao
    abstract fun recipeDao(): RecipeDao
    abstract fun recipePendingMutationDao(): RecipePendingMutationDao
    abstract fun recipeSyncStateDao(): RecipeSyncStateDao
    abstract fun taskDao(): TaskDao
    abstract fun taskPendingMutationDao(): com.chalkboard.app.data.tasks.TaskPendingMutationDao
    abstract fun taskSyncStateDao(): com.chalkboard.app.data.tasks.TaskSyncStateDao
    abstract fun dinnerPinDao(): DinnerPinDao
    abstract fun calendarEventDao(): CalendarEventDao
    abstract fun calendarPendingMutationDao(): CalendarPendingMutationDao
    abstract fun calendarSyncStateDao(): CalendarSyncStateDao
    abstract fun weightEntryDao(): WeightEntryDao
    abstract fun walkEntryDao(): WalkEntryDao
    abstract fun walkPendingMutationDao(): WalkPendingMutationDao
    abstract fun weightPendingMutationDao(): WeightPendingMutationDao
    abstract fun healthLogsSyncStateDao(): HealthLogsSyncStateDao
    abstract fun projectDao(): ProjectDao
    abstract fun projectStepDao(): ProjectStepDao
    abstract fun projectSupplyItemDao(): ProjectSupplyItemDao
    abstract fun projectPendingMutationDao(): ProjectPendingMutationDao
    abstract fun projectSyncStateDao(): ProjectSyncStateDao
    abstract fun allergenPendingMutationDao(): AllergenPendingMutationDao
    abstract fun mealPlanEntryDao(): MealPlanEntryDao
    abstract fun mealPlanSyncStateDao(): MealPlanSyncStateDao
    abstract fun shoppingListDao(): ShoppingListDao
    abstract fun workoutDao(): WorkoutDao

    companion object {
        // Adds the shopping list tables without touching existing data: seeded recipes
        // sit behind a prefs flag and would not come back after a destructive reset.
        private val MIGRATION_17_18 = object : androidx.room.migration.Migration(17, 18) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `shopping_list_items` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `quantity` TEXT NOT NULL, `aisle` TEXT NOT NULL, `checked` INTEGER NOT NULL, `updatedTs` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, `rowVersion` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `shopping_list_sync_state` (`id` INTEGER NOT NULL, `cursor` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            }
        }

        private val MIGRATION_18_19 = object : androidx.room.migration.Migration(18, 19) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `projects` ADD COLUMN `status` TEXT NOT NULL DEFAULT 'active'")
            }
        }

        private val MIGRATION_19_20 = object : androidx.room.migration.Migration(19, 20) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `recipes` ADD COLUMN `imageUrl` TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_20_21 = object : androidx.room.migration.Migration(20, 21) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `paper_pile` ADD COLUMN `updatedTs` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `paper_pile` ADD COLUMN `deleted` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `paper_pile` ADD COLUMN `rowVersion` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `paper_pile` SET `updatedTs` = `capturedAt`")
                db.execSQL("CREATE TABLE IF NOT EXISTS `document_pending_mutations` (`documentId` TEXT NOT NULL, PRIMARY KEY(`documentId`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `documents_sync_state` (`id` INTEGER NOT NULL, `cursor` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("INSERT OR IGNORE INTO `document_pending_mutations` (`documentId`) SELECT `id` FROM `paper_pile`")
            }
        }

        private val MIGRATION_21_22 = object : androidx.room.migration.Migration(21, 22) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `calendar_events` ADD COLUMN `documentIds` TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE `calendar_events` ADD COLUMN `documentIdsTs` INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_22_23 = object : androidx.room.migration.Migration(22, 23) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `updatedTs` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `deleted` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `rowVersion` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `tasks` SET `updatedTs` = `createdAt`")
                db.execSQL("CREATE TABLE IF NOT EXISTS `task_pending_mutations` (`taskId` TEXT NOT NULL, PRIMARY KEY(`taskId`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `tasks_sync_state` (`id` INTEGER NOT NULL, `cursor` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("INSERT OR IGNORE INTO `task_pending_mutations` (`taskId`) SELECT `id` FROM `tasks`")
            }
        }

        private val MIGRATION_23_24 = object : androidx.room.migration.Migration(23, 24) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `workout_entries` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `day` TEXT NOT NULL, `minutes` INTEGER NOT NULL, `notes` TEXT NOT NULL, `loggedAt` INTEGER NOT NULL, `updatedTs` INTEGER NOT NULL, `deleted` INTEGER NOT NULL, `rowVersion` INTEGER NOT NULL, PRIMARY KEY(`id`))")
                db.execSQL("CREATE TABLE IF NOT EXISTS `workout_sync_state` (`id` INTEGER NOT NULL, `cursor` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            }
        }

        private val MIGRATION_24_25 = object : androidx.room.migration.Migration(24, 25) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                // Existing rows keep rowVersion 0, so the first sync uploads them.
                db.execSQL("ALTER TABLE `pantry_items` ADD COLUMN `deleted` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `pantry_items` ADD COLUMN `rowVersion` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE TABLE IF NOT EXISTS `pantry_sync_state` (`id` INTEGER NOT NULL, `cursor` INTEGER NOT NULL, PRIMARY KEY(`id`))")
            }
        }

        private val MIGRATION_26_27 = object : androidx.room.migration.Migration(26, 27) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `assigneeId` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `assigneeName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `days` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `tasks` ADD COLUMN `doneDays` TEXT NOT NULL DEFAULT ''")
                // Refetch: a chore pulled by the previous version arrived without these columns.
                db.execSQL("DELETE FROM `tasks` WHERE id NOT IN (SELECT taskId FROM task_pending_mutations)")
                db.execSQL("DELETE FROM `tasks_sync_state`")
            }
        }

        private val MIGRATION_25_26 = object : androidx.room.migration.Migration(25, 26) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `paper_pile` ADD COLUMN `description` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `paper_pile` ADD COLUMN `files` TEXT NOT NULL DEFAULT '[]'")
            }
        }

        @Volatile
        private var instance: ChalkboardDatabase? = null

        fun get(context: Context): ChalkboardDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    ChalkboardDatabase::class.java,
                    "chalkboard.db",
                )
                    .addMigrations(MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26, MIGRATION_26_27)
                    // Pre-release app: no migration path maintained yet. Drop and
                    // recreate on schema bump; local data is disposable pre-launch.
                    .fallbackToDestructiveMigration()
                    .build().also { instance = it }
            }
    }
}
