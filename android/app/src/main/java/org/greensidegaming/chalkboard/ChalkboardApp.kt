package org.greensidegaming.chalkboard

import kotlinx.coroutines.withContext
import android.app.Application
import android.content.Context
import org.greensidegaming.chalkboard.data.ChalkboardDatabase
import org.greensidegaming.chalkboard.data.auth.AuthRepository
import org.greensidegaming.chalkboard.data.auth.TokenStore
import org.greensidegaming.chalkboard.data.billing.EntitlementRepository
import org.greensidegaming.chalkboard.data.cookbook.RecipeSeedLoader
import org.greensidegaming.chalkboard.data.cookbook.allergen.AllergenPrefs
import org.greensidegaming.chalkboard.data.mealplan.MealPlanRepository
import org.greensidegaming.chalkboard.data.health.WorkoutRepository
import org.greensidegaming.chalkboard.data.shopping.ShoppingListRepository
import org.greensidegaming.chalkboard.data.pricing.PricingRepository
import org.greensidegaming.chalkboard.data.remote.ChalkboardApi
import org.greensidegaming.chalkboard.data.remote.buildApi
import org.greensidegaming.chalkboard.data.settings.SettingsPrefs
import org.greensidegaming.chalkboard.data.sync.SyncRepository
import org.greensidegaming.chalkboard.data.sync.SyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first

class ChalkboardApp : Application() {
    val database: ChalkboardDatabase by lazy { ChalkboardDatabase.get(this) }
    val tokenStore: TokenStore by lazy { TokenStore(this) }
    private val lazyCleaner by lazy {
        object : org.greensidegaming.chalkboard.data.sync.PendingMutationCleaner {
            // Runs at logout, account change and account deletion. Everything local belongs to the household leaving,
            // so none of it may be shown to, or pushed by, the next one.
            override suspend fun clearAllPending() = withContext(Dispatchers.IO) {
                mealStore.end()
                database.clearAllTables()
                documentFiles.clear()
                AllergenPrefs(this@ChalkboardApp).clear()
                seedPrefs.edit().clear().commit()
                settingsPrefs.setSyncFailed(false)
                seedRecipes()
            }
        }
    }
    val mealStore by lazy { org.greensidegaming.chalkboard.data.cookbook.MealStore(this) }
    val api: ChalkboardApi by lazy { buildApi(tokenStore) }
    val authRepository: AuthRepository by lazy { AuthRepository(api, tokenStore, lazyCleaner) { SyncWorker.syncAll(this) } }
    val documentFiles: org.greensidegaming.chalkboard.data.inbox.DocumentFiles by lazy {
        org.greensidegaming.chalkboard.data.inbox.DocumentFiles(java.io.File(noBackupFilesDir, "doc_files"), java.io.File(cacheDir, "share"), api)
    }
    val pricingRepository: PricingRepository by lazy { PricingRepository(api) }
    val familyRepository: org.greensidegaming.chalkboard.data.family.FamilyRepository by lazy { org.greensidegaming.chalkboard.data.family.FamilyRepository(api) }
    val entitlementRepository: EntitlementRepository by lazy { EntitlementRepository(api) }
    val playBilling: org.greensidegaming.chalkboard.data.billing.PlayBilling by lazy { org.greensidegaming.chalkboard.data.billing.PlayBilling(this) }
    val deviceCalendar: org.greensidegaming.chalkboard.data.calendar.DeviceCalendarImporter by lazy {
        org.greensidegaming.chalkboard.data.calendar.DeviceCalendarImporter(this, database.calendarEventDao())
    }
    val settingsPrefs: SettingsPrefs by lazy { SettingsPrefs(this) }
    val mealPlanRepository: MealPlanRepository by lazy {
        MealPlanRepository(
            api = api,
            entryDao = database.mealPlanEntryDao(),
            syncStateDao = database.mealPlanSyncStateDao(),
            onLocalMutation = { SyncWorker.syncNow(this) },
        )
    }

    val shoppingListRepository: ShoppingListRepository by lazy {
        ShoppingListRepository(
            api = api,
            dao = database.shoppingListDao(),
            onLocalMutation = { SyncWorker.syncNow(this) },
        )
    }

    val pantryRepository: org.greensidegaming.chalkboard.data.inbox.PantryRepository by lazy {
        org.greensidegaming.chalkboard.data.inbox.PantryRepository(api, database.pantryDao())
    }

    val workoutRepository: WorkoutRepository by lazy {
        WorkoutRepository(
            api = api,
            dao = database.workoutDao(),
            onLocalMutation = { SyncWorker.syncNow(this) },
        )
    }

    val syncRepository: SyncRepository by lazy {
        SyncRepository(
            api = api,
            itemDao = database.itemDao(),
            pendingDao = database.pendingMutationDao(),
            syncStateDao = database.syncStateDao(),
            calendarDao = database.calendarEventDao(),
            calendarPendingDao = database.calendarPendingMutationDao(),
            calendarSyncStateDao = database.calendarSyncStateDao(),
            projectDao = database.projectDao(),
            projectStepDao = database.projectStepDao(),
            projectSupplyItemDao = database.projectSupplyItemDao(),
            projectPendingDao = database.projectPendingMutationDao(),
            projectSyncStateDao = database.projectSyncStateDao(),
            recipeDao = database.recipeDao(),
            recipePendingDao = database.recipePendingMutationDao(),
            recipeSyncStateDao = database.recipeSyncStateDao(),
            requestDao = database.requestDao(),
            requestPendingDao = database.requestPendingMutationDao(),
            requestSyncStateDao = database.requestSyncStateDao(),
            paperDao = database.paperDao(),
            documentPendingDao = database.documentPendingMutationDao(),
            documentSyncStateDao = database.documentSyncStateDao(),
            taskDao = database.taskDao(),
            taskPendingDao = database.taskPendingMutationDao(),
            taskSyncStateDao = database.taskSyncStateDao(),
            allergenPrefs = AllergenPrefs(this),
            allergenPendingDao = database.allergenPendingMutationDao(),
            walkDao = database.walkEntryDao(),
            weightDao = database.weightEntryDao(),
            walkPendingDao = database.walkPendingMutationDao(),
            weightPendingDao = database.weightPendingMutationDao(),
            healthLogsSyncStateDao = database.healthLogsSyncStateDao(),
            favoriteDao = database.favoriteDao(),
            onLocalMutation = { SyncWorker.syncNow(this) },
        )
    }

    private val seedPrefs by lazy { getSharedPreferences("chalkboard_seed", Context.MODE_PRIVATE) }

    private suspend fun seedRecipes() =
        RecipeSeedLoader(this, database.recipeDao()).seedIfNeeded(seedPrefs)

    override fun onCreate() {
        super.onCreate()
        org.greensidegaming.chalkboard.ads.Ads.init(this)
        org.greensidegaming.chalkboard.data.cookbook.CookTimers.createChannels(this)
        SyncWorker.schedulePeriodic(this)
        CoroutineScope(Dispatchers.IO).launch { seedRecipes() }
        // One time: recipes synced before the server sent step amounts re-download from the start.
        CoroutineScope(Dispatchers.IO).launch {
            if (!settingsPrefs.recipePartsResync.first()) {
                database.recipeSyncStateDao().clear()
                settingsPrefs.setRecipePartsResync()
                SyncWorker.syncNow(this@ChalkboardApp)
            }
        }
        // Pantry is written from several screens; watching the table covers all of them.
        CoroutineScope(Dispatchers.IO).launch {
            database.pantryDao().observePendingCount().collect { if (it > 0) SyncWorker.syncNow(this@ChalkboardApp) }
        }
    }
}
