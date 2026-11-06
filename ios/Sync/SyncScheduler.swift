import Foundation

@MainActor
final class SyncScheduler: ObservableObject {
    private let syncables: [Syncable]
    @Published var lastError: String?

    init(_ syncables: [Syncable]) {
        self.syncables = syncables
    }

    func syncAll() async {
        for s in syncables {
            do {
                _ = try await s.sync()
            } catch {
                lastError = "\(s.name): \(error)"
            }
        }
    }
}
