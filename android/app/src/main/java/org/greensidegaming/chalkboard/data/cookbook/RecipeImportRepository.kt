package org.greensidegaming.chalkboard.data.cookbook

import org.greensidegaming.chalkboard.data.remote.ChalkboardApi

interface RecipeImportRepository {
    suspend fun importFromUrl(url: String): ImportRecipeResponse
    suspend fun checkDuplicates(title: String, ingredients: List<String>): DedupResponse
    suspend fun cloneCommunityRecipe(id: String, force: Boolean = false): CommunityRecipeDto
    suspend fun listCommunity(search: String, cuisine: String, protein: String, dietary: String, cursor: String): CommunityListResponse
    suspend fun publishToCommunity(recipeId: String): RecipeDto
    suspend fun flagRecipe(id: String): FlagResponse
}

class DuplicateRecipeException(val title: String) : Exception("already in your cookbook")

class RecipeImportRepositoryImpl(private val api: ChalkboardApi) : RecipeImportRepository {

    override suspend fun importFromUrl(url: String): ImportRecipeResponse {
        val resp = api.importRecipe(ImportUrlRequest(url = url))
        if (resp.code() == 403) throw ForbiddenException()
        if (!resp.isSuccessful) throw Exception("import failed: ${resp.code()}")
        return resp.body() ?: throw Exception("empty import response")
    }

    override suspend fun checkDuplicates(title: String, ingredients: List<String>): DedupResponse {
        val resp = api.dedupCheck(DedupCheckRequest(title = title, ingredients = ingredients))
        if (!resp.isSuccessful) throw Exception("dedup-check failed: ${resp.code()}")
        return resp.body() ?: throw Exception("empty dedup response")
    }

    override suspend fun cloneCommunityRecipe(id: String, force: Boolean): CommunityRecipeDto {
        val resp = api.cloneCommunityRecipe(id, force)
        if (resp.code() == 409) {
            val body = resp.errorBody()?.string().orEmpty()
            val title = Regex("\"title\"\\s*:\\s*\"([^\"]*)\"").find(body)?.groupValues?.get(1).orEmpty()
            throw DuplicateRecipeException(title)
        }
        if (!resp.isSuccessful) throw Exception("clone failed: ${resp.code()}")
        return resp.body() ?: throw Exception("empty clone response")
    }

    override suspend fun listCommunity(search: String, cuisine: String, protein: String, dietary: String, cursor: String): CommunityListResponse {
        val resp = api.listCommunityRecipes(search = search, cuisine = cuisine, protein = protein, dietary = dietary, cursor = cursor)
        if (resp.code() == 403) throw ForbiddenException()
        if (!resp.isSuccessful) throw Exception("list community failed: ${resp.code()}")
        return resp.body() ?: throw Exception("empty list response")
    }

    override suspend fun publishToCommunity(recipeId: String): RecipeDto {
        val resp = api.publishToCommunity(PublishCommunityRequest(recipeId = recipeId))
        if (resp.code() == 409) throw Exception("Edit this recipe before sharing it with the community")
        if (!resp.isSuccessful) throw Exception("publish failed: ${resp.code()}")
        return resp.body() ?: throw Exception("empty publish response")
    }

    override suspend fun flagRecipe(id: String): FlagResponse {
        val resp = api.flagCommunityRecipe(id)
        if (!resp.isSuccessful) throw Exception("flag failed: ${resp.code()}")
        return resp.body() ?: throw Exception("empty flag response")
    }
}

class ForbiddenException : Exception("plus subscription required")
