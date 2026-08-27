package com.chalkboard.app.ui.cookbook

import com.chalkboard.app.data.cookbook.CommunityRecipeDto
import com.chalkboard.app.data.cookbook.DedupCandidate
import com.chalkboard.app.data.cookbook.DedupResponse
import com.chalkboard.app.data.cookbook.ImportRecipeResponse
import com.chalkboard.app.data.cookbook.ImportedRecipeDto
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
        val vm = ImportRecipeViewModel(fakeRepo(importResult = ImportRecipeResponse(imported, emptyList())))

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
        val vm = ImportRecipeViewModel(fakeRepo(importResult = ImportRecipeResponse(imported, candidates)))

        vm.importFromUrl("https://example.com/recipe")

        val state = vm.state.first { it !is ImportRecipeState.Loading && it !is ImportRecipeState.Idle }
        assertTrue("expected DedupCheck, got $state", state is ImportRecipeState.DedupCheck)
        val dedup = state as ImportRecipeState.DedupCheck
        assertEquals(candidates, dedup.candidates)
        assertEquals(imported, dedup.imported)
    }

    @Test
    fun cloneCommunitySuccessEmitsReady() = runBlocking {
        val cloned = CommunityRecipeDto(
            id = "c1",
            title = "Community Pasta",
            cookSource = "## pasta",
            ingredients = "flour\neggs",
        )
        val vm = ImportRecipeViewModel(fakeRepo(cloneResult = cloned))

        vm.cloneCommunity("c1")

        val state = vm.state.first { it !is ImportRecipeState.Loading && it !is ImportRecipeState.Idle }
        assertTrue("expected Ready, got $state", state is ImportRecipeState.Ready)
        assertEquals("Community Pasta", (state as ImportRecipeState.Ready).imported.title)
    }

    @Test
    fun networkErrorEmitsError() = runBlocking {
        val vm = ImportRecipeViewModel(fakeRepo(shouldThrow = true))

        vm.importFromUrl("https://example.com/recipe")

        val state = vm.state.first { it !is ImportRecipeState.Loading && it !is ImportRecipeState.Idle }
        assertTrue("expected Error, got $state", state is ImportRecipeState.Error)
    }
}

private fun fakeRepo(
    importResult: ImportRecipeResponse = ImportRecipeResponse(ImportedRecipeDto("", "", emptyList()), emptyList()),
    cloneResult: CommunityRecipeDto = CommunityRecipeDto(id = "", title = ""),
    shouldThrow: Boolean = false,
): RecipeImportRepository = object : RecipeImportRepository {
    override suspend fun importFromUrl(url: String): ImportRecipeResponse {
        if (shouldThrow) throw Exception("network error")
        return importResult
    }

    override suspend fun checkDuplicates(title: String, ingredients: List<String>): DedupResponse {
        if (shouldThrow) throw Exception("network error")
        return DedupResponse(emptyList())
    }

    override suspend fun cloneCommunityRecipe(id: String): CommunityRecipeDto {
        if (shouldThrow) throw Exception("network error")
        return cloneResult
    }
}
