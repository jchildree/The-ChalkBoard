package org.greensidegaming.chalkboard.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import org.greensidegaming.chalkboard.data.calendar.CalendarEvent
import org.greensidegaming.chalkboard.data.calendar.CalendarEventDao
import org.greensidegaming.chalkboard.data.calendar.CalendarPendingMutationDao
import org.greensidegaming.chalkboard.data.calendar.CalendarPendingMutationEntity
import org.greensidegaming.chalkboard.data.calendar.CalendarSyncState
import org.greensidegaming.chalkboard.data.calendar.CalendarSyncStateDao
import org.greensidegaming.chalkboard.data.cookbook.CookbookConverters
import org.greensidegaming.chalkboard.data.cookbook.DinnerPin
import org.greensidegaming.chalkboard.data.cookbook.DinnerPinDao
import org.greensidegaming.chalkboard.data.cookbook.Favorite
import org.greensidegaming.chalkboard.data.cookbook.FavoriteDao
import org.greensidegaming.chalkboard.data.cookbook.RecipeDao
import org.greensidegaming.chalkboard.data.cookbook.RecipeEntity
import org.greensidegaming.chalkboard.data.cookbook.RecipePendingMutationDao
import org.greensidegaming.chalkboard.data.cookbook.RecipePendingMutationEntity
import org.greensidegaming.chalkboard.data.cookbook.allergen.AllergenPendingMutationDao
import org.greensidegaming.chalkboard.data.cookbook.allergen.AllergenPendingMutationEntity
import org.greensidegaming.chalkboard.data.cookbook.RecipeSyncState
import org.greensidegaming.chalkboard.data.cookbook.RecipeSyncStateDao
import org.greensidegaming.chalkboard.data.health.HealthLogsSyncState
import org.greensidegaming.chalkboard.data.health.HealthLogsSyncStateDao
import org.greensidegaming.chalkboard.data.health.WalkEntry
import org.greensidegaming.chalkboard.data.health.WalkEntryDao
import org.greensidegaming.chalkboard.data.health.WalkPendingMutationDao
import org.greensidegaming.chalkboard.data.health.WalkPendingMutationEntity
import org.greensidegaming.chalkboard.data.health.WeightEntry
import org.greensidegaming.chalkboard.data.health.WeightEntryDao
import org.greensidegaming.chalkboard.data.health.WeightPendingMutationDao
import org.greensidegaming.chalkboard.data.health.WeightPendingMutationEntity
import org.greensidegaming.chalkboard.data.inbox.InboxConverters
import org.greensidegaming.chalkboard.data.inbox.PantryDao
import org.greensidegaming.chalkboard.data.inbox.PantryItemEntity
import org.greensidegaming.chalkboard.data.inbox.DocumentPendingMutationDao
import org.greensidegaming.chalkboard.data.inbox.DocumentPendingMutationEntity
import org.greensidegaming.chalkboard.data.inbox.DocumentSyncState
import org.greensidegaming.chalkboard.data.inbox.DocumentSyncStateDao
import org.greensidegaming.chalkboard.data.inbox.PaperDao
import org.greensidegaming.chalkboard.data.inbox.PaperEntity
import org.greensidegaming.chalkboard.data.inbox.RequestDao
import org.greensidegaming.chalkboard.data.inbox.RequestEntity
import org.greensidegaming.chalkboard.data.inbox.RequestPendingMutationDao
import org.greensidegaming.chalkboard.data.inbox.RequestPendingMutationEntity
import org.greensidegaming.chalkboard.data.inbox.RequestSyncState
import org.greensidegaming.chalkboard.data.inbox.RequestSyncStateDao
import org.greensidegaming.chalkboard.data.projects.Project
import org.greensidegaming.chalkboard.data.projects.ProjectDao
import org.greensidegaming.chalkboard.data.projects.ProjectPendingMutationDao
import org.greensidegaming.chalkboard.data.projects.ProjectPendingMutationEntity
import org.greensidegaming.chalkboard.data.projects.ProjectStep
import org.greensidegaming.chalkboard.data.projects.ProjectStepDao
import org.greensidegaming.chalkboard.data.projects.ProjectSupplyItem
import org.greensidegaming.chalkboard.data.projects.ProjectSupplyItemDao
import org.greensidegaming.chalkboard.data.projects.ProjectSyncState
import org.greensidegaming.chalkboard.data.projects.ProjectSyncStateDao
import org.greensidegaming.chalkboard.data.sync.ItemDao
import org.greensidegaming.chalkboard.data.sync.ItemEntity
import org.greensidegaming.chalkboard.data.sync.PendingMutationDao
import org.greensidegaming.chalkboard.data.sync.PendingMutationEntity
import org.greensidegaming.chalkboard.data.sync.SyncState
import org.greensidegaming.chalkboard.data.sync.SyncStateDao
import org.greensidegaming.chalkboard.data.mealplan.MealPlanEntry
import org.greensidegaming.chalkboard.data.mealplan.MealPlanEntryDao
import org.greensidegaming.chalkboard.data.mealplan.MealPlanSyncState
import org.greensidegaming.chalkboard.data.mealplan.MealPlanSyncStateDao
import org.greensidegaming.chalkboard.data.shopping.ShoppingListDao
import org.greensidegaming.chalkboard.data.shopping.ShoppingListItem
import org.greensidegaming.chalkboard.data.shopping.ShoppingListSyncState
import org.greensidegaming.chalkboard.data.health.WorkoutDao
import org.greensidegaming.chalkboard.data.health.WorkoutEntry
import org.greensidegaming.chalkboard.data.health.WorkoutSyncState
import org.greensidegaming.chalkboard.data.tasks.TaskDao
import org.greensidegaming.chalkboard.data.tasks.TaskEntity

internal const val DB_VERSION = 29

@Database(
    entities = [
        Household::class,
        ItemEntity::class,
        PendingMutationEntity::class,
        SyncState::class,
        PantryItemEntity::class,
        org.greensidegaming.chalkboard.data.inbox.PantrySyncState::class,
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
        Favorite::class,
        CalendarEvent::class,
        CalendarPendingMutationEntity::class,
        CalendarSyncState::class,
        TaskEntity::class,
        org.greensidegaming.chalkboard.data.tasks.TaskPendingMutationEntity::class,
        org.greensidegaming.chalkboard.data.tasks.TaskSyncState::class,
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
    version = DB_VERSION,
    exportSchema = true,
)
@TypeConverters(InboxConverters::class, CookbookConverters::class)
abstract class ChalkboardDatabase : RoomDatabase() {
    abstract fun householdDao(): HouseholdDao
    abstract fun itemDao(): ItemDao
    abstract fun pendingMutationDao(): PendingMutationDao
    abstract fun syncStateDao(): SyncStateDao
    abstract fun syncStatusDao(): org.greensidegaming.chalkboard.data.sync.SyncStatusDao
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
    abstract fun taskPendingMutationDao(): org.greensidegaming.chalkboard.data.tasks.TaskPendingMutationDao
    abstract fun taskSyncStateDao(): org.greensidegaming.chalkboard.data.tasks.TaskSyncStateDao
    abstract fun dinnerPinDao(): DinnerPinDao
    abstract fun favoriteDao(): FavoriteDao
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

        private val MIGRATION_28_29 = object : androidx.room.migration.Migration(28, 29) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS `recipe_favorites` (`recipeId` TEXT NOT NULL, `favorite` INTEGER NOT NULL, `updatedTs` INTEGER NOT NULL, `pending` INTEGER NOT NULL, PRIMARY KEY(`recipeId`))")
            }
        }

        private val MIGRATION_27_28 = object : androidx.room.migration.Migration(27, 28) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `project_supply_items` ADD COLUMN `priceCents` INTEGER")
            }
        }

        private val MIGRATION_25_26 = object : androidx.room.migration.Migration(25, 26) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `paper_pile` ADD COLUMN `description` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `paper_pile` ADD COLUMN `files` TEXT NOT NULL DEFAULT '[]'")
            }
        }

        internal val MIGRATIONS by lazy {
            arrayOf(
                MIGRATION_17_18,
                MIGRATION_18_19,
                MIGRATION_19_20,
                MIGRATION_20_21,
                MIGRATION_21_22,
                MIGRATION_22_23,
                MIGRATION_23_24,
                MIGRATION_24_25,
                MIGRATION_25_26,
                MIGRATION_26_27,
                MIGRATION_27_28,
                MIGRATION_28_29,
            )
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
                    // No destructive fallback: a version bump without a migration must fail loudly
                    // instead of erasing the phone. Releases start at version 27.
                    .addMigrations(*MIGRATIONS)
                    .build().also { instance = it }
            }
    }
}
