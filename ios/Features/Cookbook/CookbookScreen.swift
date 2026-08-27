import SwiftUI

struct CookbookScreen: View {
    @ObservedObject var vm: CookbookViewModel
    @State private var editing: RecipeDto?
    @State private var showImport = false
    @State private var shareURL: URL?
    var importVM: ImportRecipeViewModel?

    var body: some View {
        NavigationStack {
            ScrollView {
                LazyVStack(spacing: 12) {
                    Toggle("Hide recipes with my allergens", isOn: Binding(
                        get: { vm.hideFlagged },
                        set: { vm.setHideFlagged($0) }
                    ))
                    .font(ChalkText.bodyMedium)
                    .padding(.horizontal, 4)

                    ForEach(vm.rows) { row in
                        NavigationLink {
                            RecipeDetail(vm: vm, row: row, onEdit: { editing = row.recipe })
                        } label: {
                            RecipeCard(row: row, pinned: vm.pinnedId == row.id)
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(16)
            }
            .navigationTitle("Cookbook")
            .toolbar {
                ToolbarItem(placement: .primaryAction) {
                    HStack(spacing: 4) {
                        if importVM != nil {
                            Button { showImport = true } label: {
                                Image(systemName: "square.and.arrow.down")
                            }
                        }
                        Button { vm.exportCookbook() } label: {
                            Image(systemName: "arrow.up.doc")
                        }
                        Button { editing = RecipeDto(id: UUID().uuidString) } label: {
                            Image(systemName: "plus")
                        }
                    }
                }
            }
            .onChange(of: vm.exportedPDF) { url in
                if url != nil { shareURL = url }
            }
            .sheet(isPresented: Binding(
                get: { shareURL != nil },
                set: { if !$0 { shareURL = nil; vm.exportedPDF = nil } }
            )) {
                if let url = shareURL {
                    ShareLink(item: url, subject: Text("My Cookbook"), message: Text("Cookbook PDF"))
                }
            }
            .sheet(item: $editing) { recipe in
                RecipeEditor(recipe: recipe) { vm.save($0); editing = nil }
            }
            .sheet(isPresented: $showImport) {
                if let ivm = importVM {
                    ImportRecipeView(
                        vm: ivm,
                        communityRecipes: vm.rows.filter { $0.recipe.isCommunity }.map { $0.recipe },
                        onDismiss: {
                            showImport = false
                            if case .ready(let dto) = ivm.state {
                                var recipe = RecipeDto(id: UUID().uuidString)
                                recipe.title = dto.title
                                recipe.cookSource = dto.cookSource
                                recipe.ingredients = RecipeDto.join(dto.ingredients)
                                editing = recipe
                            }
                        }
                    )
                }
            }
        }
    }
}

private struct RecipeCard: View {
    let row: RecipeRow
    let pinned: Bool

    var body: some View {
        ChalkCard {
            HStack {
                Text(row.recipe.title).font(ChalkText.titleMedium)
                Spacer()
                if pinned { ChalkBadge("Dinner") }
            }
            Text("\(row.recipe.minutes) min - \(row.matchedCount)/\(row.totalCount) in pantry")
                .font(ChalkText.bodySmall)
                .foregroundColor(Chalk.ink.opacity(0.7))
            if !row.warnings.isEmpty {
                ChalkBadge(row.warnings.joined(separator: ", "), container: Chalk.errorWash, content: Chalk.error)
                    .padding(.top, 4)
            }
        }
    }
}

private struct RecipeDetail: View {
    @ObservedObject var vm: CookbookViewModel
    let row: RecipeRow
    let onEdit: () -> Void
    @State private var servings: Int = 1
    @State private var showCookMode = false

    private var scaled: ParsedRecipeDto? {
        guard let parsed = row.recipe.parsed else { return nil }
        let base = max(parsed.servings, 1)
        return scaleParsed(parsed, factor: Double(servings) / Double(base))
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text(row.recipe.description).font(ChalkText.bodyLarge)

                Stepper("Servings: \(servings)", value: $servings, in: 1...24)
                    .font(ChalkText.bodyMedium)
                    .onAppear { servings = max(row.recipe.parsed?.servings ?? 1, 1) }

                section("Ingredients") {
                    ForEach(ingredientItems, id: \.id) { item in
                        HStack {
                            Image(systemName: item.matched ? "checkmark.circle.fill" : "circle")
                                .foregroundColor(item.matched ? Chalk.success : Chalk.border)
                            Text(item.label).font(ChalkText.bodyMedium)
                        }
                    }
                }

                section("Steps") {
                    ForEach(Array(row.recipe.stepLines.enumerated()), id: \.offset) { i, step in
                        Text("\(i + 1). \(step)").font(ChalkText.bodyMedium)
                    }
                }

                ChalkButton(vm.pinnedId == row.id ? "Unpin dinner" : "Pin as dinner") {
                    vm.togglePin(row.id)
                }
                ChalkSecondaryButton("Cook mode") { showCookMode = true }
                ChalkSecondaryButton("Edit") { onEdit() }
                Button("Delete", role: .destructive) { vm.delete(row.id) }
                    .font(ChalkText.bodyMedium)
            }
            .padding(20)
        }
        .navigationTitle(row.recipe.title)
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $showCookMode) {
            CookModeSheet(steps: row.recipe.stepLines)
        }
    }

    private struct IngredientItem { let id: Int; let label: String; let matched: Bool }

    private var ingredientItems: [IngredientItem] {
        if let scaled {
            return scaled.ingredients.enumerated().map { i, ing in
                let q = ing.quantity == ing.quantity.rounded()
                    ? String(Int(ing.quantity))
                    : String(format: "%.2g", ing.quantity)
                let label = "\(q) \(ing.unit) \(ing.name)".replacingOccurrences(of: "  ", with: " ")
                    .trimmingCharacters(in: .whitespaces)
                return IngredientItem(id: i, label: label, matched: row.matched.contains(ing.name))
            }
        }
        return row.recipe.ingredientLines.enumerated().map { i, line in
            IngredientItem(id: i, label: line, matched: row.matched.contains(line))
        }
    }

    @ViewBuilder
    private func section<C: View>(_ title: String, @ViewBuilder content: () -> C) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title).font(ChalkText.titleMedium).foregroundColor(Chalk.purpleText)
            content()
        }
    }
}
