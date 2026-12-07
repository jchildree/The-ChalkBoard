package org.greensidegaming.chalkboard.ui.cookbook

import org.greensidegaming.chalkboard.ui.launchWrite
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.app.NotificationCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.greensidegaming.chalkboard.ChalkboardApp
import org.greensidegaming.chalkboard.data.billing.EntitlementRepository
import org.greensidegaming.chalkboard.data.cookbook.DinnerPin
import org.greensidegaming.chalkboard.data.cookbook.DinnerPinDao
import org.greensidegaming.chalkboard.data.cookbook.RecipeDao
import org.greensidegaming.chalkboard.data.cookbook.RecipeEntity
import org.greensidegaming.chalkboard.data.cookbook.RecipeImportRepositoryImpl
import org.greensidegaming.chalkboard.data.cookbook.StepTimer
import org.greensidegaming.chalkboard.data.cookbook.allergen.AllergenPrefs
import org.greensidegaming.chalkboard.data.cookbook.allergen.allAllergens
import org.greensidegaming.chalkboard.data.cookbook.allergen.avoidedInRecipe
import org.greensidegaming.chalkboard.data.cookbook.extractTimers
import org.greensidegaming.chalkboard.data.cookbook.stockChecks
import org.greensidegaming.chalkboard.data.inbox.PantryDao
import org.greensidegaming.chalkboard.data.remote.ChalkboardApi
import org.greensidegaming.chalkboard.data.shopping.LineItemDto
import org.greensidegaming.chalkboard.data.shopping.ShoppingListRepository
import org.greensidegaming.chalkboard.data.sync.SyncRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RecipeRow(
    val recipe: RecipeEntity,
    val warnings: List<String> = emptyList(),
    // Pantry name to count, for the per-ingredient check marks.
    val stock: List<Pair<String, Int>> = emptyList(),
    // Matched once here, off the main thread, not while the list draws.
    val checks: List<Boolean> = recipe.stockChecks(stock),
)

data class CookbookUiState(
    val loaded: Boolean = false,
    val rows: List<RecipeRow> = emptyList(),
    val allRows: List<RecipeRow> = emptyList(),
    val pinnedId: String? = null,
    val allAllergens: List<String> = emptyList(),
    val avoided: Set<String> = emptySet(),
    val hideFlagged: Boolean = false,
)

sealed interface ExportEvent {
    data class Saved(val uri: Uri) : ExportEvent
    data object Error : ExportEvent
}

sealed interface PublishEvent {
    data object Success : PublishEvent
    data class Error(val message: String) : PublishEvent
}

class CookbookViewModel(
    private val recipeDao: RecipeDao,
    private val pantryDao: PantryDao,
    private val dinnerPinDao: DinnerPinDao,
    private val onPinned: suspend (String) -> Unit = {},
    private val syncRepository: SyncRepository,
    private val allergenPrefs: AllergenPrefs,
    private val api: ChalkboardApi,
    private val appContext: Context,
    private val importRepository: RecipeImportRepositoryImpl,
    private val entitlementRepository: EntitlementRepository,
    private val shoppingList: ShoppingListRepository,
    private val settingsPrefs: org.greensidegaming.chalkboard.data.settings.SettingsPrefs,
) : ViewModel() {

    val altitudeFeet: StateFlow<Int?> = settingsPrefs.altitudeFeet.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Starts true so the prompt cannot flash before the saved answer loads.
    val altitudeAsked: StateFlow<Boolean> = settingsPrefs.altitudeAsked.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    fun setAltitude(feet: Int) { viewModelScope.launch { settingsPrefs.setAltitude(feet) } }

    fun skipAltitudePrompt() { viewModelScope.launch { settingsPrefs.setAltitudeAsked() } }


    fun addToShoppingList(lines: List<LineItemDto>) {
        viewModelScope.launch { shoppingList.addAll(lines) }
    }

    private val _exportEvents = MutableSharedFlow<ExportEvent>(extraBufferCapacity = 1)
    val exportEvents: SharedFlow<ExportEvent> = _exportEvents

    private val _publishEvents = MutableSharedFlow<PublishEvent>(extraBufferCapacity = 1)
    val publishEvents: SharedFlow<PublishEvent> = _publishEvents

    private val _isPlusActive = MutableStateFlow(false)
    val isPlusActive: StateFlow<Boolean> = _isPlusActive

    private val _timerState = MutableStateFlow(CookTimerState())
    val timerState: StateFlow<CookTimerState> = _timerState.asStateFlow()

    private val countdownJobs = mutableMapOf<Int, Job>()

    fun loadTimersForStep(stepText: String) {
        cancelCountdowns()
        _timerState.value = CookTimerState(timers = extractTimers(stepText))
    }

    /** Picks the time to run for a range timer that has not started yet. */
    fun setTimerSeconds(index: Int, seconds: Long) {
        _timerState.update { state ->
            if (index in state.remaining) return@update state
            state.copy(timers = state.timers.mapIndexed { i, t -> if (i == index) t.copy(seconds = seconds) else t })
        }
    }

    /** Timers are independent: any of them can run, several at once. */
    fun startTimer(context: Context, index: Int) {
        val timer = _timerState.value.timers.getOrNull(index) ?: return
        countdownJobs.remove(index)?.cancel()
        _timerState.update { it.copy(remaining = it.remaining + (index to timer.seconds)) }
        countdownJobs[index] = viewModelScope.launch {
            var remaining = timer.seconds
            while (remaining > 0) {
                delay(1_000)
                remaining--
                _timerState.update { it.copy(remaining = it.remaining + (index to remaining)) }
            }
            postTimerNotification(context, timer)
        }
    }

    fun resetTimer(index: Int) {
        countdownJobs.remove(index)?.cancel()
        _timerState.update { it.copy(remaining = it.remaining - index) }
    }

    private fun cancelCountdowns() {
        countdownJobs.values.forEach { it.cancel() }
        countdownJobs.clear()
    }

    private fun postTimerNotification(context: Context, timer: StepTimer) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val openIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent()
        val pi = PendingIntent.getActivity(
            context, 0, openIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, "cook_timers")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Timer done")
            .setContentText(timer.label)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        nm.notify(timer.label.hashCode(), notification)
    }

    val uiState: StateFlow<CookbookUiState> = combine(
        recipeDao.observeAll(),
        pantryDao.observeAll(),
        dinnerPinDao.observe(),
        allergenPrefs.avoided,
        allergenPrefs.hideFlagged,
    ) { recipes, pantry, pin, avoided, hideFlagged ->
        val stock = pantry.map { it.name to it.quantity }
        val allRows = recipes.map { RecipeRow(it, avoidedInRecipe(it.allergens, avoided), stock) }
        val rows = allRows
            .filterNot { hideFlagged && it.warnings.isNotEmpty() }
        CookbookUiState(
            loaded = true,
            rows = rows,
            allRows = allRows,
            pinnedId = pin?.recipeId,
            allAllergens = allAllergens(recipes.map { it.allergens }),
            avoided = avoided,
            hideFlagged = hideFlagged,
        )
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CookbookUiState(),
    )

    fun toggleAvoid(allergen: String) {
        viewModelScope.launch { syncRepository.toggleAllergen(allergen) }
    }

    fun setHideFlagged(hide: Boolean) {
        viewModelScope.launch { allergenPrefs.setHideFlagged(hide) }
    }

    init {
        viewModelScope.launch {
            if (recipeDao.count() == 0) {
                for (recipe in SEED_RECIPES) {
                    recipeDao.upsert(recipe)
                }
            }
        }
        viewModelScope.launch {
            val ent = entitlementRepository.get()
            _isPlusActive.value = ent.plan == "plus" && ent.status == "active"
        }
    }

    fun publishToCommunity(recipeId: String) {
        viewModelScope.launch {
            try {
                importRepository.publishToCommunity(recipeId)
                val entity = uiState.value.rows.find { it.recipe.id == recipeId }?.recipe
                if (entity != null) {
                    recipeDao.upsert(entity.copy(isCommunity = true))
                }
                _publishEvents.tryEmit(PublishEvent.Success)
            } catch (e: Exception) {
                _publishEvents.tryEmit(PublishEvent.Error(e.message ?: "Unknown error"))
            }
        }
    }

    fun addRecipe(
        title: String,
        description: String,
        minutes: Int,
        cuisine: String,
        protein: String,
        ingredients: List<String>,
        steps: List<String>,
        allergens: List<String>,
        cookSource: String = "",
        imageUrl: String = "",
    ) {
        // ponytail: server parses cook_source; the edited recipe shows raw
        // source until the next sync returns parsed. Add a Kotlin parser only if
        // offline structured preview is requested.
        viewModelScope.launch {
            syncRepository.createRecipe(
                title = title,
                description = description,
                minutes = minutes,
                ingredients = ingredients,
                steps = steps,
                allergens = allergens,
                cuisine = cuisine,
                protein = protein,
                cookSource = cookSource,
                imageUrl = imageUrl,
            )
            org.greensidegaming.chalkboard.ads.Ads.afterUserAdd(newRecipe = true)
        }
    }

    fun refresh() {
        viewModelScope.launch { syncRepository.syncRecipes() }
    }

    fun editRecipe(recipe: RecipeEntity) {
        viewModelScope.launch {
            syncRepository.updateRecipe(recipe)
        }
    }

    fun deleteRecipe(id: String) {
        viewModelScope.launchWrite {
            syncRepository.deleteRecipe(id)
        }
    }

    fun exportCookbook() {
        viewModelScope.launch {
            val response = runCatching { api.exportRecipesPdf() }.getOrNull()
            val body = response?.body()
            if (body == null) {
                _exportEvents.tryEmit(ExportEvent.Error)
                return@launch
            }
            val bytes = runCatching { body.bytes() }.getOrNull()
            if (bytes == null) {
                _exportEvents.tryEmit(ExportEvent.Error)
                return@launch
            }
            val uri = savePdfToDownloads(bytes)
            if (uri == null) {
                _exportEvents.tryEmit(ExportEvent.Error)
            } else {
                _exportEvents.tryEmit(ExportEvent.Saved(uri))
            }
        }
    }

    private fun savePdfToDownloads(bytes: ByteArray): Uri? {
        val resolver = appContext.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, "cookbook.pdf")
            put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
        }
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Downloads.EXTERNAL_CONTENT_URI
        }
        val uri = resolver.insert(collection, values) ?: return null
        resolver.openOutputStream(uri)?.use { it.write(bytes) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        return uri
    }

    fun togglePin(recipeId: String) {
        viewModelScope.launch {
            if (uiState.value.pinnedId == recipeId) {
                dinnerPinDao.clear()
            } else {
                dinnerPinDao.set(DinnerPin(recipeId = recipeId))
                onPinned(recipeId)
            }
        }
    }

    companion object {
        private val SEED_RECIPES = listOf(
            RecipeEntity(
                id = "seed-spaghetti",
                title = "Weeknight Spaghetti",
                description = "Simple tomato and garlic pasta the kids will eat.",
                minutes = 25,
                ingredients = listOf("spaghetti", "canned tomatoes", "garlic", "olive oil", "parmesan"),
                steps = listOf(
                    "Boil the spaghetti until al dente.",
                    "Simmer tomatoes with garlic in olive oil.",
                    "Toss pasta in sauce and top with parmesan.",
                ),
                allergens = listOf("wheat", "milk"),
                cuisine = "Italian",
                protein = "none",
                updatedTs = 0L,
                deleted = false,
                rowVersion = 0,
            ),
            RecipeEntity(
                id = "seed-tacos",
                title = "Sheet-Pan Chicken Tacos",
                description = "Roast, shred, wrap. One pan, little cleanup.",
                minutes = 35,
                ingredients = listOf("chicken thighs", "tortillas", "onion", "lime", "cumin"),
                steps = listOf(
                    "Season chicken with cumin and roast on a sheet pan.",
                    "Shred the chicken and squeeze lime over it.",
                    "Warm tortillas and fill with chicken and onion.",
                ),
                allergens = listOf("wheat"),
                cuisine = "Mexican",
                protein = "chicken",
                updatedTs = 0L,
                deleted = false,
                rowVersion = 0,
            ),
            RecipeEntity(
                id = "seed-stirfry",
                title = "Veggie Fried Rice",
                description = "Use up leftover rice and whatever is in the crisper.",
                minutes = 20,
                ingredients = listOf("cooked rice", "eggs", "peas", "carrots", "soy sauce"),
                steps = listOf(
                    "Scramble the eggs and set aside.",
                    "Stir-fry peas and carrots, then add rice.",
                    "Fold in eggs and soy sauce and heat through.",
                ),
                allergens = listOf("egg", "soy"),
                cuisine = "Asian",
                protein = "egg",
                updatedTs = 0L,
                deleted = false,
                rowVersion = 0,
            ),
            RecipeEntity(
                id = "seed-oats",
                title = "Overnight Oats",
                description = "Grab-and-go breakfast, made the night before.",
                minutes = 5,
                ingredients = listOf("rolled oats", "milk", "chia seeds", "honey"),
                steps = listOf(
                    "Combine oats, milk, chia seeds, and honey in a jar.",
                    "Stir well and refrigerate overnight.",
                ),
                allergens = listOf("milk"),
                cuisine = "American",
                protein = "none",
                updatedTs = 0L,
                deleted = false,
                rowVersion = 0,
            ),
        )

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as ChalkboardApp
                CookbookViewModel(
                    recipeDao = app.database.recipeDao(),
                    pantryDao = app.database.pantryDao(),
                    dinnerPinDao = app.database.dinnerPinDao(),
                    onPinned = { app.mealPlanRepository.replacePlannedDinner(java.time.LocalDate.now().toString(), it) },
                    syncRepository = app.syncRepository,
                    allergenPrefs = AllergenPrefs(app),
                    api = app.api,
                    appContext = app.applicationContext,
                    importRepository = RecipeImportRepositoryImpl(app.api),
                    entitlementRepository = EntitlementRepository(app.api),
                    shoppingList = app.shoppingListRepository,
                    settingsPrefs = app.settingsPrefs,
                )
            }
        }
    }
}
