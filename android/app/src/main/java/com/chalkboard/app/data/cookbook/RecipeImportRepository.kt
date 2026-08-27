package com.chalkboard.app.data.cookbook

import com.chalkboard.app.data.remote.ChalkboardApi

interface RecipeImportRepository {
    suspend fun importFromUrl(url: String): ImportRecipeResponse
    suspend fun checkDuplicates(title: String, ingredients: List<String>): DedupResponse
    suspend fun cloneCommunityRecipe(id: String): CommunityRecipeDto
}

class RecipeImportRepositoryImpl(private val api: ChalkboardApi) : RecipeImportRepository {

    override suspend fun importFromUrl(url: String): ImportRecipeResponse {
        val resp = api.importRecipe(ImportUrlRequest(url = url))
        if (!resp.isSuccessful) throw Exception("import failed: ${resp.code()}")
        return resp.body() ?: throw Exception("empty import response")
    }

    override suspend fun checkDuplicates(title: String, ingredients: List<String>): DedupResponse {
        val resp = api.dedupCheck(DedupCheckRequest(title = title, ingredients = ingredients))
        if (!resp.isSuccessful) throw Exception("dedup-check failed: ${resp.code()}")
        return resp.body() ?: throw Exception("empty dedup response")
    }

    override suspend fun cloneCommunityRecipe(id: String): CommunityRecipeDto {
        val resp = api.cloneCommunityRecipe(id)
        if (!resp.isSuccessful) throw Exception("clone failed: ${resp.code()}")
        return resp.body() ?: throw Exception("empty clone response")
    }
}
