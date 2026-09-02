import XCTest
@testable import Chalkboard

@MainActor
final class ImportRecipeViewModelTests: XCTestCase {

    private func makeVM(repo: RecipeImportRepositoryProtocol) -> ImportRecipeViewModel {
        ImportRecipeViewModel(repo: repo)
    }

    func testImportFromURLNoDuplicatesBecomesReady() async {
        let repo = MockImportRepo(
            importResult: .success(ImportedRecipeDto(cookSource: "https://example.com", title: "Pasta", ingredients: ["flour"])),
            dedupResult: .success(DedupResponse(candidates: []))
        )
        let vm = makeVM(repo: repo)
        await vm.importFromURL("https://example.com")
        if case .ready(let dto) = vm.state {
            XCTAssertEqual(dto.title, "Pasta")
        } else {
            XCTFail("expected .ready, got \(vm.state)")
        }
    }

    func testImportFromURLWithDuplicatesBecomesDedupCheck() async {
        let candidate = DedupCandidate(id: "abc", title: "Old Pasta", titleSimilarity: 0.9, ingredientOverlap: 0.8)
        let repo = MockImportRepo(
            importResult: .success(ImportedRecipeDto(cookSource: "https://example.com", title: "Pasta", ingredients: ["flour"])),
            dedupResult: .success(DedupResponse(candidates: [candidate]))
        )
        let vm = makeVM(repo: repo)
        await vm.importFromURL("https://example.com")
        if case .dedupCheck(let candidates, _) = vm.state {
            XCTAssertEqual(candidates.count, 1)
            XCTAssertEqual(candidates[0].id, "abc")
        } else {
            XCTFail("expected .dedupCheck, got \(vm.state)")
        }
    }

    func testCloneCommunityBecomesReady() async {
        var cloned = RecipeDto(id: "cloned-1")
        cloned.title = "Community Pie"
        cloned.cookSource = "community"
        cloned.ingredients = "flour\nbutter"
        let repo = MockImportRepo(cloneResult: .success(cloned))
        let vm = makeVM(repo: repo)
        await vm.cloneCommunity(id: "cloned-1")
        if case .ready(let dto) = vm.state {
            XCTAssertEqual(dto.title, "Community Pie")
        } else {
            XCTFail("expected .ready, got \(vm.state)")
        }
    }

    func testNetworkErrorBecomesError() async {
        let repo = MockImportRepo(importResult: .failure(ApiError.transport("offline")))
        let vm = makeVM(repo: repo)
        await vm.importFromURL("https://example.com")
        if case .error = vm.state {
            XCTAssertTrue(true)
        } else {
            XCTFail("expected .error, got \(vm.state)")
        }
    }
}

private final class MockImportRepo: RecipeImportRepositoryProtocol {
    var importResult: Result<ImportedRecipeDto, Error> = .success(ImportedRecipeDto(cookSource: "", title: "", ingredients: []))
    var dedupResult: Result<DedupResponse, Error> = .success(DedupResponse(candidates: []))
    var cloneResult: Result<RecipeDto, Error> = .success(RecipeDto(id: "mock"))

    init(
        importResult: Result<ImportedRecipeDto, Error>? = nil,
        dedupResult: Result<DedupResponse, Error>? = nil,
        cloneResult: Result<RecipeDto, Error>? = nil
    ) {
        if let r = importResult { self.importResult = r }
        if let r = dedupResult { self.dedupResult = r }
        if let r = cloneResult { self.cloneResult = r }
    }

    func importFromURL(_ url: String) async throws -> ImportedRecipeDto {
        try importResult.get()
    }

    func checkDuplicates(title: String, ingredients: [String]) async throws -> DedupResponse {
        try dedupResult.get()
    }

    func cloneCommunityRecipe(id: String) async throws -> RecipeDto {
        try cloneResult.get()
    }
}
