import Foundation
import GRDB

struct RecipeRow: Identifiable, Equatable {
    let recipe: RecipeDto
    let matched: Set<String>
    let warnings: [String]

    var id: String { recipe.id }
    var matchedCount: Int { matched.count }
    var totalCount: Int { recipe.ingredientLines.count }
}

@MainActor
final class CookbookViewModel: ObservableObject {
    @Published private(set) var rows: [RecipeRow] = []
    @Published private(set) var pinnedId: String?
    @Published private(set) var allAllergensList: [String] = []
    @Published private(set) var avoided: Set<String> = []
    @Published var hideFlagged: Bool = false

    @Published var exportedPDF: URL?

    private let db: AppDatabase
    private let recipes: RecipeSyncRepository
    private let pins: DinnerPinStore
    private let prefs: AllergenPrefs
    private let pantryNames: () -> [String]
    private let api: ApiClient?

    init(
        db: AppDatabase,
        recipes: RecipeSyncRepository,
        pins: DinnerPinStore,
        api: ApiClient? = nil,
        prefs: AllergenPrefs = AllergenPrefs(),
        pantryNames: @escaping () -> [String] = { [] }
    ) {
        self.db = db
        self.recipes = recipes
        self.pins = pins
        self.api = api
        self.prefs = prefs
        self.pantryNames = pantryNames
        seedIfEmpty()
        refresh()
    }

    func exportCookbook() {
        guard let api else { return }
        Task {
            guard let data = try? await api.exportRecipesPdf(), !data.isEmpty else { return }
            let dir = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask).first!
            let url = dir.appendingPathComponent("cookbook.pdf")
            try? data.write(to: url)
            await MainActor.run { exportedPDF = url }
        }
    }

    func refresh() {
        let all = (try? recipes.recipes())?.filter { !$0.deleted } ?? []
        pinnedId = (try? pins.current())?.recipeId
        avoided = prefs.avoided
        hideFlagged = prefs.hideFlagged
        let pantry = pantryNames()
        allAllergensList = allAllergens(all.map { $0.allergenList })
        rows = all
            .map { recipe in
                RecipeRow(
                    recipe: recipe,
                    matched: pantryMatch(recipe.ingredientLines, pantry: pantry),
                    warnings: avoidedInRecipe(recipe.allergenList, avoided: avoided)
                )
            }
            .filter { !(hideFlagged && !$0.warnings.isEmpty) }
    }

    func togglePin(_ recipeId: String) {
        if pinnedId == recipeId {
            try? pins.clear()
        } else {
            try? pins.set(recipeId: recipeId, now: Self.now())
        }
        refresh()
    }

    func toggleAvoid(_ allergen: String) {
        prefs.toggle(allergen)
        refresh()
    }

    func setHideFlagged(_ hide: Bool) {
        prefs.setHideFlagged(hide)
        refresh()
    }

    func save(_ recipe: RecipeDto) {
        var dto = recipe
        dto.updatedTs = Self.now()
        try? recipes.enqueue(dto)
        refresh()
    }

    func delete(_ id: String) {
        guard var dto = (try? recipes.recipes())?.first(where: { $0.id == id }) else { return }
        dto.deleted = true
        dto.updatedTs = Self.now()
        try? recipes.enqueue(dto)
        refresh()
    }

    private func seedIfEmpty() {
        guard ((try? recipes.recipes())?.isEmpty ?? true) else { return }
        try? db.dbQueue.write { dbc in
            for dto in Self.seedRecipes {
                try Recipe(dto: dto).save(dbc)
            }
        }
    }

    static func now() -> Int64 { Int64(Date().timeIntervalSince1970 * 1000) }

    static let seedRecipes: [RecipeDto] = [
        seed("seed-spaghetti", "Weeknight Spaghetti", "Simple tomato and garlic pasta the kids will eat.",
             25, "Italian", "none",
             ["spaghetti", "canned tomatoes", "garlic", "olive oil", "parmesan"],
             ["Boil the spaghetti until al dente.", "Simmer tomatoes with garlic in olive oil.", "Toss pasta in sauce and top with parmesan."],
             ["milk", "wheat"]),
        seed("seed-tacos", "Sheet-Pan Chicken Tacos", "Roast, shred, wrap. One pan, little cleanup.",
             35, "Mexican", "chicken",
             ["chicken thighs", "tortillas", "onion", "lime", "cumin"],
             ["Season chicken with cumin and roast on a sheet pan.", "Shred the chicken and squeeze lime over it.", "Warm tortillas and fill with chicken and onion."],
             ["wheat"]),
        seed("seed-stirfry", "Veggie Fried Rice", "Use up leftover rice and whatever is in the crisper.",
             20, "Asian", "egg",
             ["cooked rice", "eggs", "peas", "carrots", "soy sauce"],
             ["Scramble the eggs and set aside.", "Stir-fry peas and carrots, then add rice.", "Fold in eggs and soy sauce and heat through."],
             ["egg", "soy"]),
        seed("seed-oats", "Overnight Oats", "Grab-and-go breakfast, made the night before.",
             5, "American", "none",
             ["rolled oats", "milk", "chia seeds", "honey"],
             ["Combine oats, milk, chia seeds, and honey in a jar.", "Stir well and refrigerate overnight."],
             ["milk"]),
    ]

    private static func seed(
        _ id: String, _ title: String, _ description: String, _ minutes: Int,
        _ cuisine: String, _ protein: String,
        _ ingredients: [String], _ steps: [String], _ allergens: [String]
    ) -> RecipeDto {
        RecipeDto(
            id: id, title: title, description: description, minutes: minutes,
            cuisine: cuisine, protein: protein,
            ingredients: RecipeDto.join(ingredients),
            steps: RecipeDto.join(steps),
            allergens: allergens.joined(separator: ", ")
        )
    }
}
