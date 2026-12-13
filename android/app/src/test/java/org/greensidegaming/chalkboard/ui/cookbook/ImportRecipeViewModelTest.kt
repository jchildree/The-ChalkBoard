package org.greensidegaming.chalkboard.ui.cookbook

import org.greensidegaming.chalkboard.data.billing.EntitlementDto
import org.greensidegaming.chalkboard.data.cookbook.CommunityListResponse
import org.greensidegaming.chalkboard.data.cookbook.CommunityRecipeDto
import org.greensidegaming.chalkboard.data.cookbook.DedupResponse
import org.greensidegaming.chalkboard.data.cookbook.FlagResponse
import org.greensidegaming.chalkboard.data.cookbook.ForbiddenException
import org.greensidegaming.chalkboard.data.cookbook.ImportRecipeResponse
import org.greensidegaming.chalkboard.data.cookbook.ImportedRecipeDto
import org.greensidegaming.chalkboard.data.cookbook.RecipeDto
import org.greensidegaming.chalkboard.data.cookbook.RecipeImportRepository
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
    fun eachLinkGetsItsOwnResultToConfirm() {
        val repo = object : RecipeImportRepository by fakeRepo() {
            override suspend fun importFromUrl(url: String): ImportRecipeResponse {
                if ("bad" in url) throw Exception("import failed: 422")
                return ImportRecipeResponse(ImportedRecipeDto("", url, emptyList()), emptyList())
            }
        }
        val vm = makeVm(repo)

        vm.importFromUrls("https://a.test/1\n\n  bad.test/2 https://a.test/1")

        val results = vm.urlImports.value
        assertEquals(listOf("https://a.test/1", "https://bad.test/2"), results.map { it.url })
        assertTrue(results[0].recipe != null && !results[0].added)
        assertTrue(results[1].recipe == null && results[1].error != null)

        vm.markAdded(results[0].url)
        vm.skipImport(results[1].url)
        assertEquals(listOf(true), vm.urlImports.value.map { it.added })
        assertTrue(!vm.urlLoading.value)
    }

    @Test
    fun addsEveryPickedRecipeInOneGo() = runBlocking {
        val saved = mutableListOf<String>()
        val pasta = CommunityRecipeDto(id = "c1", title = "Community Pasta")
        val soup = CommunityRecipeDto(id = "c2", title = "Soup")
        val cake = CommunityRecipeDto(id = "c3", title = "Cake")
        val vm = localVm(listOf(pasta, soup, cake), saved, existing = emptyList())

        listOf(pasta, soup, cake, cake).forEach(vm::toggleSelected)
        vm.addSelected()

        val state = vm.state.first { it is ImportRecipeState.Added } as ImportRecipeState.Added
        assertEquals(2, state.count)
        assertEquals(listOf("Community Pasta", "Soup"), saved)
        assertTrue(vm.selected.value.isEmpty())
    }

    @Test
    fun aTitleAlreadyHeldStaysPickedUntilConfirmed() = runBlocking {
        val saved = mutableListOf<String>()
        val pasta = CommunityRecipeDto(id = "c1", title = "Community Pasta")
        val soup = CommunityRecipeDto(id = "c2", title = "Soup")
        val vm = localVm(listOf(pasta, soup), saved, existing = listOf("community pasta"))

        vm.toggleSelected(pasta)
        vm.toggleSelected(soup)
        vm.addSelected()

        val dup = vm.state.first { it is ImportRecipeState.Duplicate } as ImportRecipeState.Duplicate
        assertEquals(listOf("Community Pasta"), dup.titles)
        assertEquals(1, dup.added)
        assertEquals(setOf("c1"), vm.selected.value.keys)

        vm.addSelected(force = true)
        vm.state.first { it is ImportRecipeState.Added }
        assertEquals(listOf("Soup", "Community Pasta"), saved)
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

private fun localVm(
    recipes: List<CommunityRecipeDto>,
    saved: MutableList<String>,
    existing: List<String>,
): ImportRecipeViewModel = ImportRecipeViewModel(
    repository = fakeRepo(listResult = CommunityListResponse(recipes, "")),
    getEntitlement = { EntitlementDto("plus", "active") },
    saveLocal = { saved += it.title },
    localTitles = { existing },
)
