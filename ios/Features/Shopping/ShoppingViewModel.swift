import Foundation
import GRDB

enum SourceMode { case adHoc, calendar }

struct ShoppingUiState: Equatable {
    var mode: SourceMode = .adHoc
    var selectedRecipeIds: Set<String> = []
    var rangeStart: Int64? = nil
    var rangeEnd: Int64? = nil
    var scale: Double = 1.0
    var result: AggregateResponse? = nil
    var struckThrough: Set<String> = []
    var loading: Bool = false
    var error: String? = nil
    var calendarNote: String? = nil
}

@MainActor
final class ShoppingViewModel: ObservableObject {
    @Published private(set) var recipes: [RecipeDto] = []
    @Published private(set) var state = ShoppingUiState()

    private let api: ApiClient
    private let recipeRepo: RecipeSyncRepository
    private let pins: DinnerPinStore
    private let db: AppDatabase

    init(api: ApiClient, recipeRepo: RecipeSyncRepository, pins: DinnerPinStore, db: AppDatabase) {
        self.api = api
        self.recipeRepo = recipeRepo
        self.pins = pins
        self.db = db
        refresh()
    }

    func refresh() {
        recipes = (try? recipeRepo.recipes())?.filter { !$0.deleted } ?? []
    }

    func setMode(_ mode: SourceMode) {
        state.mode = mode
        state.error = nil
    }

    func toggleRecipe(_ id: String) {
        if state.selectedRecipeIds.contains(id) {
            state.selectedRecipeIds.remove(id)
        } else {
            state.selectedRecipeIds.insert(id)
        }
    }

    func setRange(start: Int64?, end: Int64?) {
        state.rangeStart = start
        state.rangeEnd = end
    }

    func setScale(_ scale: Double) {
        state.scale = scale
    }

    func generate() {
        guard !state.loading else { return }
        state.loading = true
        state.error = nil
        state.calendarNote = nil

        Task {
            do {
                let ids: [String]
                var note: String? = nil

                switch state.mode {
                case .adHoc:
                    ids = Array(state.selectedRecipeIds)
                case .calendar:
                    guard let start = state.rangeStart, let end = state.rangeEnd else {
                        state.loading = false
                        state.error = "Pick a start and end date."
                        return
                    }
                    let events = (try? allCalendarEvents()) ?? []
                    let pinnedId = (try? pins.current())?.recipeId
                    ids = recipeIdsInRange(events: events, pinnedRecipeId: pinnedId, start: start, end: end)
                    note = "Calendar events carry no recipe link; range mode uses the pinned dinner only."
                }

                guard !ids.isEmpty else {
                    state.loading = false
                    state.error = "No recipes to aggregate."
                    state.calendarNote = note
                    return
                }

                let req = AggregateRequest(recipeIds: ids, scale: state.scale)
                let response = try await api.aggregateShopping(req)
                let pantry = pantryNames()
                let allNames = response.aisles.flatMap { $0.items }.map { $0.name }
                    + response.ungrouped.map { $0.name }
                let struck = pantryMatch(allNames, pantry: pantry)
                state.result = response
                state.struckThrough = struck
                state.calendarNote = note
                state.loading = false
            } catch {
                state.loading = false
                state.error = error.localizedDescription
            }
        }
    }

    private func allCalendarEvents() throws -> [ShoppingCalendarEvent] {
        try db.dbQueue.read { dbc in
            try CalendarEvent.fetchAll(dbc).map {
                ShoppingCalendarEvent(startsAt: $0.startsAt, endsAt: $0.endsAt, deleted: $0.deleted)
            }
        }
    }

    private func pantryNames() -> [String] {
        (try? db.dbQueue.read { dbc in
            try PantryItem.fetchAll(dbc).map { $0.name }
        }) ?? []
    }
}
