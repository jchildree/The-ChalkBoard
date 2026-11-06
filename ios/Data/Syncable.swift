import Foundation

protocol Syncable {
    var name: String { get }
    /// Runs one push/pull round and returns how many rows changed locally.
    func sync() async throws -> Int
}

extension RecipeSyncRepository: Syncable {
    var name: String { "recipes" }
}
