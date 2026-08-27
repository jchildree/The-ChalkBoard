import Foundation

protocol RecipeImportRepositoryProtocol {
    func importFromURL(_ url: String) async throws -> ImportedRecipeDto
    func checkDuplicates(title: String, ingredients: [String]) async throws -> DedupResponse
    func cloneCommunityRecipe(id: String) async throws -> RecipeDto
}

@MainActor
final class ImportRecipeViewModel: ObservableObject {
    enum State {
        case idle
        case loading
        case dedupCheck(candidates: [DedupCandidate], imported: ImportedRecipeDto)
        case ready(ImportedRecipeDto)
        case error(String)
    }

    @Published var state: State = .idle

    private let repo: RecipeImportRepositoryProtocol
    var onImportReady: ((ImportedRecipeDto) -> Void)?

    init(repo: RecipeImportRepositoryProtocol) {
        self.repo = repo
    }

    func importFromURL(_ url: String) async {
        state = .loading
        do {
            let imported = try await repo.importFromURL(url)
            let dedup = try await repo.checkDuplicates(title: imported.title, ingredients: imported.ingredients)
            if dedup.candidates.isEmpty {
                state = .ready(imported)
            } else {
                state = .dedupCheck(candidates: dedup.candidates, imported: imported)
            }
        } catch {
            state = .error(error.localizedDescription)
        }
    }

    func confirmImport(_ imported: ImportedRecipeDto) {
        state = .ready(imported)
        onImportReady?(imported)
    }

    func cloneCommunity(id: String) async {
        state = .loading
        do {
            let recipe = try await repo.cloneCommunityRecipe(id: id)
            let dto = ImportedRecipeDto(
                cookSource: recipe.cookSource,
                title: recipe.title,
                ingredients: recipe.ingredientLines
            )
            state = .ready(dto)
            onImportReady?(dto)
        } catch {
            state = .error(error.localizedDescription)
        }
    }
}

final class DefaultRecipeImportRepository: RecipeImportRepositoryProtocol {
    private let api: ApiClient

    init(api: ApiClient) {
        self.api = api
    }

    func importFromURL(_ url: String) async throws -> ImportedRecipeDto {
        try await api.importRecipe(ImportRecipeRequest(cookSource: url, title: "", ingredients: []))
    }

    func checkDuplicates(title: String, ingredients: [String]) async throws -> DedupResponse {
        try await api.dedupCheckRecipe(DedupCheckRequest(title: title, ingredients: ingredients))
    }

    func cloneCommunityRecipe(id: String) async throws -> RecipeDto {
        try await api.cloneCommunityRecipe(id: id)
    }
}
