import Foundation
import GRDB

struct MealPlanUiState: Equatable {
    var weekStart: Date = currentWeekMonday()
    var entries: [MealPlanEntry] = []
    var recipes: [Recipe] = []
    var shoppingResult: AggregateResponse? = nil
    var loading: Bool = false
    var error: String? = nil
}

@MainActor
final class MealPlanViewModel: ObservableObject {
    @Published private(set) var state = MealPlanUiState()

    private let repo: MealPlanRepository
    private let db: AppDatabase
    private var observation: AnyDatabaseCancellable?

    init(repo: MealPlanRepository, db: AppDatabase) {
        self.repo = repo
        self.db = db
        startObserving()
        loadRecipes()
    }

    private func startObserving() {
        let obs = ValueObservation.tracking { dbc in
            try MealPlanEntry.filter(Column("deleted") == false).fetchAll(dbc)
        }
        observation = obs.start(in: db.dbQueue, onError: { _ in }) { [weak self] entries in
            self?.state.entries = entries
        }
    }

    private func loadRecipes() {
        state.recipes = (try? db.dbQueue.read { dbc in
            try Recipe.filter(Column("deleted") == false).fetchAll(dbc)
        }) ?? []
    }

    func previousWeek() {
        state.weekStart = Calendar.current.date(byAdding: .weekOfYear, value: -1, to: state.weekStart) ?? state.weekStart
    }

    func nextWeek() {
        state.weekStart = Calendar.current.date(byAdding: .weekOfYear, value: 1, to: state.weekStart) ?? state.weekStart
    }

    func addEntry(recipeId: String, date: Date, mealType: String) {
        let entry = MealPlanEntry(
            id: UUID().uuidString,
            recipeId: recipeId,
            plannedDate: isoDate(date),
            mealType: mealType,
            servings: 2,
            updatedTs: Int64(Date().timeIntervalSince1970 * 1000),
            deleted: false,
            rowVersion: 0
        )
        try? repo.save(entry)
    }

    func removeEntry(id: String) {
        try? repo.delete(id: id)
    }

    func addToShoppingList() {
        guard !state.loading else { return }
        state.loading = true
        state.error = nil
        let start = isoDate(state.weekStart)
        let end = isoDate(Calendar.current.date(byAdding: .day, value: 6, to: state.weekStart) ?? state.weekStart)
        Task {
            do {
                let result = try await repo.shoppingList(startDate: start, endDate: end)
                state.shoppingResult = result
            } catch {
                state.error = error.localizedDescription
            }
            state.loading = false
        }
    }
}

private func currentWeekMonday() -> Date {
    var cal = Calendar.current
    cal.firstWeekday = 2
    let comps = cal.dateComponents([.yearForWeekOfYear, .weekOfYear], from: Date())
    return cal.date(from: comps) ?? Date()
}

private func isoDate(_ date: Date) -> String {
    let fmt = DateFormatter()
    fmt.dateFormat = "yyyy-MM-dd"
    fmt.locale = Locale(identifier: "en_US_POSIX")
    return fmt.string(from: date)
}
