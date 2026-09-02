import Foundation

extension ApiClient {
    func exportRecipesPdf() async throws -> Data {
        try await download("v1/recipes/export.pdf", method: "GET")
    }
}
