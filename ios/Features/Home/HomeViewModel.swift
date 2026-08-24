import Foundation
import GRDB

@MainActor
final class HomeViewModel: ObservableObject {
    @Published var tonight: TonightDinner? = nil
    @Published var reminders: [Reminder] = []
    @Published var expanded: Bool = false

    private let db: AppDatabase
    private let dinnerPinStore: DinnerPinStore

    init(db: AppDatabase, dinnerPinStore: DinnerPinStore) {
        self.db = db
        self.dinnerPinStore = dinnerPinStore
    }

    func refresh() async {
        do {
            let pin = try dinnerPinStore.current()
            let recipes = try await db.dbQueue.read { try Recipe.fetchAll($0) }
            let pantry = try await db.dbQueue.read { try PantryItem.fetchAll($0) }
            let requests = try await db.dbQueue.read { dbc in
                try Request
                    .filter(Column("deleted") == false)
                    .filter(Column("status") != "done")
                    .fetchAll(dbc)
            }
            tonight = computeTonight(pin: pin, recipes: recipes, pantry: pantry)
            reminders = buildReminders(pantry: pantry, requests: requests)
        } catch {
            // leave previous state intact on read failure
        }
    }
}
