import Foundation

protocol Syncable {
    var name: String { get }
    func sync() async throws
}

// RecipeSyncRepository.sync() returns Int; a value-returning witness satisfies
// the Void requirement.
extension RecipeSyncRepository: Syncable {
    var name: String { "recipes" }
}
