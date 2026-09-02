import Foundation

extension ApiClient {
    func importRecipe(_ req: ImportRecipeRequest) async throws -> ImportedRecipeDto {
        try await send("v1/recipes/import", method: "POST", body: req, as: ImportedRecipeDto.self)
    }

    func dedupCheckRecipe(_ req: DedupCheckRequest) async throws -> DedupResponse {
        try await send("v1/recipes/dedup-check", method: "POST", body: req, as: DedupResponse.self)
    }

    func cloneCommunityRecipe(id: String) async throws -> RecipeDto {
        let nobody: String? = nil
        return try await send("v1/recipes/community/\(id)/clone", method: "POST", body: nobody, as: RecipeDto.self)
    }
}
