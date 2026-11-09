package com.chalkboard.app.ui.cookbook

import com.chalkboard.app.data.billing.EntitlementDto
import com.chalkboard.app.data.cookbook.CommunityListResponse
import com.chalkboard.app.data.cookbook.CommunityRecipeDto
import com.chalkboard.app.data.cookbook.DedupCandidate
import com.chalkboard.app.data.cookbook.DedupResponse
import com.chalkboard.app.data.cookbook.DuplicateRecipeException
import com.chalkboard.app.data.cookbook.FlagResponse
import com.chalkboard.app.data.cookbook.ForbiddenException
import com.chalkboard.app.data.cookbook.ImportRecipeResponse
import com.chalkboard.app.data.cookbook.ImportedRecipeDto
import com.chalkboard.app.data.cookbook.RecipeDto
import com.chalkboard.app.data.cookbook.RecipeImportRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ImportRecipeViewModelTest {

    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun importFromUrlWithNoDuplicatesEmitsReady() = runBlocking {
        val imported = ImportedRecipeDto(
            cookSource = "https://example.com/recipe",
            title = "Banana Bread",
            ingredients = listOf("bananas", "flour", "sugar"),
        )
        val vm = makeVm(fakeRepo(importResult = ImportRecipeResponse(imported, emptyList())))

        vm.importFromUrl("https://example.com/recipe")

        val state = vm.state.first { it !is ImportRecipeState.Loading && it !is ImportRecipeState.Idle }
        assertTrue("expected Ready, got $state", state is ImportRecipeState.Ready)
        assertEquals(imported, (state as ImportRecipeState.Ready).imported)
    }

    @Test
    fun importFromUrlWithDuplicatesEmitsDedupCheck() = runBlocking {
        val imported = ImportedRecipeDto(
            cookSource = "https://example.com/recipe",
            title = "Banana Bread",
            ingredients = listOf("bananas", "flour", "sugar"),
        )
        val candidates = listOf(
            DedupCandidate(id = "r1", title = "Banana Loaf", titleSimilarity = 0.85, ingredientOverlap = 0.90),
        )
        val vm = makeVm(fakeRepo(importResult = ImportRecipeResponse(imported, candidates)))

        vm.importFromUrl("https://example.com/recipe")

        val state = vm.state.first { it !is ImportRecipeState.Loading && it !is ImportRecipeState.Idle }
        assertTrue("expected DedupCheck, got $state", state is ImportRecipeState.DedupCheck)
        val dedup = state as ImportRecipeState.DedupCheck
        assertEquals(candidates, dedup.candidates)
        assertEquals(imported, dedup.imported)
    }

    @Test
    fun cloneOfAnExistingRecipeAsksBeforeAddingAgain() = runBlocking {
        val repo = object : RecipeImportRepository by fakeRepo() {
            override suspend fun cloneCommunityRecipe(id: String, force: Boolean): CommunityRecipeDto {
                if (!force) throw DuplicateRecipeException("Community Pasta")
                return CommunityRecipeDto(id = id, title = "Community Pasta")
            }
        }
        val vm = makeVm(repo)

        vm.cloneCommunity("c1")
        val dup = vm.state.first { it is ImportRecipeState.Duplicate } as ImportRecipeState.Duplicate
        assertEquals("Community Pasta", dup.title)

        vm.cloneCommunity(dup.id, force = true)
        assertTrue(vm.state.first { it is ImportRecipeState.Added } is ImportRecipeState.Added)
    }

    @Test
    fun cloneCommunitySuccessEmitsAdded() = runBlocking {
        val cloned = CommunityRecipeDto(
            id = "c1",
            title = "Community Pasta",
            cookSource = "## pasta",
            ingredients = "flour\neggs",
        )
        val vm = makeVm(fakeRepo(cloneResult = cloned))

        vm.cloneCommunity("c1")

        val state = vm.state.first { it !is ImportRecipeState.Loading && it !is ImportRecipeState.Idle }
        assertTrue("expected Added, got $state", state is ImportRecipeState.Added)
        assertEquals("Community Pasta", (state as ImportRecipeState.Added).title)
    }

    @Test
    fun networkErrorEmitsError() = runBlocking {
        val vm = makeVm(fakeRepo(shouldThrow = true))

        vm.importFromUrl("https://example.com/recipe")

        val state = vm.state.first { it !is ImportRecipeState.Loading && it !is ImportRecipeState.Idle }
        assertTrue("expected Error, got $state", state is ImportRecipeState.Error)
    }

    @Test
    fun loadCommunity_plusActive_emitsLoaded() = runBlocking {
        val recipes = listOf(CommunityRecipeDto(id = "r1", title = "Pasta"))
        val vm = makeVm(
            repo = fakeRepo(listResult = CommunityListResponse(recipes, "")),
            entitlement = EntitlementDto("plus", "active"),
        )

        val state = vm.communityState.first { it !is CommunityUiState.Loading }
        assertTrue("expected Loaded, got $state", state is CommunityUiState.Loaded)
        assertEquals(recipes, (state as CommunityUiState.Loaded).recipes)
    }

    @Test
    fun loadCommunity_freePlan_emitsLocked() = runBlocking {
        val vm = makeVm(
            repo = fakeRepo(),
            entitlement = EntitlementDto("free", "inactive"),
        )

        val state = vm.communityState.first { it !is CommunityUiState.Loading }
        assertTrue("expected Locked, got $state", state is CommunityUiState.Locked)
    }

    @Test
    fun loadCommunity_forbiddenFromServer_emitsLocked() = runBlocking {
        val vm = makeVm(
            repo = fakeRepo(listThrows = ForbiddenException()),
            entitlement = EntitlementDto("plus", "active"),
        )

        val state = vm.communityState.first { it !is CommunityUiState.Loading }
        assertTrue("expected Locked, got $state", state is CommunityUiState.Locked)
    }

    @Test
    fun flagRecipe_optimisticallyRemovesFromList() = runBlocking {
        val recipes = listOf(
            CommunityRecipeDto(id = "r1", title = "Pasta"),
            CommunityRecipeDto(id = "r2", title = "Tacos"),
        )
        val vm = makeVm(
            repo = fakeRepo(listResult = CommunityListResponse(recipes, "")),
            entitlement = EntitlementDto("plus", "active"),
        )
        vm.communityState.first { it is CommunityUiState.Loaded }

        vm.flagRecipe("r1") {}

        val state = vm.communityState.value as CommunityUiState.Loaded
        assertEquals(1, state.recipes.size)
        assertEquals("r2", state.recipes.first().id)
    }

    @Test
    fun flagRecipe_hiddenGlobally_invokesCallback() = runBlocking {
        val recipes = listOf(CommunityRecipeDto(id = "r1", title = "Pasta"))
        var callbackFired = false
        val vm = makeVm(
            repo = fakeRepo(
                listResult = CommunityListResponse(recipes, ""),
                flagResult = FlagResponse(hiddenGlobally = true),
            ),
            entitlement = EntitlementDto("plus", "active"),
        )
        vm.communityState.first { it is CommunityUiState.Loaded }

        vm.flagRecipe("r1") { callbackFired = true }

        // allow coroutine to complete
        dispatcher.scheduler.advanceUntilIdle()
        assertTrue(callbackFired)
    }
}

private fun makeVm(
    repo: RecipeImportRepository = fakeRepo(),
    entitlement: EntitlementDto = EntitlementDto("free", "inactive"),
): ImportRecipeViewModel = ImportRecipeViewModel(
    repository = repo,
    getEntitlement = { entitlement },
)

private fun fakeRepo(
    importResult: ImportRecipeResponse = ImportRecipeResponse(ImportedRecipeDto("", "", emptyList()), emptyList()),
    cloneResult: CommunityRecipeDto = CommunityRecipeDto(id = "", title = ""),
    listResult: CommunityListResponse = CommunityListResponse(emptyList(), ""),
    flagResult: FlagResponse = FlagResponse(hiddenGlobally = false),
    shouldThrow: Boolean = false,
    listThrows: Exception? = null,
): RecipeImportRepository = object : RecipeImportRepository {
    override suspend fun importFromUrl(url: String): ImportRecipeResponse {
        if (shouldThrow) throw Exception("network error")
        return importResult
    }

    override suspend fun checkDuplicates(title: String, ingredients: List<String>): DedupResponse {
        if (shouldThrow) throw Exception("network error")
        return DedupResponse(emptyList())
    }

    override suspend fun cloneCommunityRecipe(id: String, force: Boolean): CommunityRecipeDto {
        if (shouldThrow) throw Exception("network error")
        return cloneResult
    }

    override suspend fun listCommunity(
        search: String,
        cuisine: String,
        protein: String,
        dietary: String,
        cursor: String,
    ): CommunityListResponse {
        listThrows?.let { throw it }
        if (shouldThrow) throw Exception("network error")
        return listResult
    }

    override suspend fun publishToCommunity(recipeId: String): RecipeDto {
        if (shouldThrow) throw Exception("network error")
        return RecipeDto(
            id = recipeId, title = "", description = "", minutes = 0,
            cuisine = "", protein = "", ingredients = "", allergens = "",
            updatedTs = 0, deleted = false, rowVersion = 0, isCommunity = true,
        )
    }

    override suspend fun flagRecipe(id: String): FlagResponse {
        if (shouldThrow) throw Exception("network error")
        return flagResult
    }
}
