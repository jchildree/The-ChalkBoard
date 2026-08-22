import SwiftUI

struct RecipeEditor: View {
    @Environment(\.dismiss) private var dismiss
    let recipe: RecipeDto
    let onSave: (RecipeDto) -> Void

    @State private var title: String
    @State private var minutes: String
    @State private var ingredients: String
    @State private var steps: String
    @State private var allergens: String
    @State private var cookSource: String

    init(recipe: RecipeDto, onSave: @escaping (RecipeDto) -> Void) {
        self.recipe = recipe
        self.onSave = onSave
        _title = State(initialValue: recipe.title)
        _minutes = State(initialValue: recipe.minutes == 0 ? "" : String(recipe.minutes))
        _ingredients = State(initialValue: recipe.ingredients)
        _steps = State(initialValue: recipe.steps)
        _allergens = State(initialValue: recipe.allergens)
        _cookSource = State(initialValue: recipe.cookSource)
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 12) {
                    ChalkTextField("Title", text: $title)
                    ChalkTextField("Minutes", text: $minutes, keyboard: .numberPad)
                    field("Ingredients (one per line)", $ingredients)
                    field("Steps (one per line)", $steps)
                    ChalkTextField("Allergens (comma separated)", text: $allergens)
                    field("Cooklang source (optional)", $cookSource)
                    ChalkButton("Save", enabled: !title.isEmpty) { save() }
                }
                .padding(20)
            }
            .navigationTitle("Recipe")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
            }
        }
    }

    private func field(_ label: String, _ text: Binding<String>) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            Text(label).font(ChalkText.labelSmall).foregroundColor(Chalk.ink.opacity(0.7))
            TextEditor(text: text)
                .font(ChalkText.bodyMedium)
                .frame(minHeight: 80)
                .padding(8)
                .overlay(RoundedRectangle(cornerRadius: ChalkShape.cornerMedium).stroke(Chalk.inputBorder, lineWidth: 1))
        }
    }

    private func save() {
        var dto = recipe
        dto.title = title
        dto.minutes = Int(minutes) ?? 0
        dto.ingredients = ingredients
        dto.steps = steps
        dto.allergens = allergens
        dto.cookSource = cookSource
        onSave(dto)
    }
}
