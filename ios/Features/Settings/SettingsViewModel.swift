import Foundation
import Combine

@MainActor
final class SettingsViewModel: ObservableObject {
    @Published private(set) var entitlement = EntitlementDto(plan: "free", status: "inactive", updatedTs: 0)
    @Published private(set) var subscribing = false
    @Published private(set) var tipsEnabled: Bool

    private let repo: EntitlementRepository
    private let prefs: SettingsPrefs

    init(repo: EntitlementRepository, prefs: SettingsPrefs) {
        self.repo = repo
        self.prefs = prefs
        self.tipsEnabled = prefs.tipsEnabled
    }

    func load() async {
        if let dto = try? await repo.get() { entitlement = dto }
    }

    func subscribe() {
        guard !subscribing else { return }
        subscribing = true
        Task {
            defer { subscribing = false }
            // ponytail: stub token mirrors Android Play Billing stub; real StoreKit 2 flow deferred
            if let dto = try? await repo.subscribe(plan: "plus", token: "stub-purchase-token") {
                entitlement = dto
            }
        }
    }

    func setTipsEnabled(_ enabled: Bool) {
        prefs.setTipsEnabled(enabled)
        tipsEnabled = enabled
    }
}
