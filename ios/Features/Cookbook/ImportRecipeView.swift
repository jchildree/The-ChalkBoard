import SwiftUI

struct ImportRecipeView: View {
    @ObservedObject var vm: ImportRecipeViewModel
    let communityRecipes: [RecipeDto]
    let onDismiss: () -> Void

    @State private var selectedTab = 0
    @State private var urlText = ""
    @State private var showDedup = false

    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                Picker("", selection: $selectedTab) {
                    Text("Community").tag(0)
                    Text("From URL").tag(1)
                }
                .pickerStyle(.segmented)
                .padding(16)

                if selectedTab == 0 {
                    communityTab
                } else {
                    urlTab
                }
            }
            .navigationTitle("Import Recipe")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { onDismiss() }
                }
            }
            .sheet(isPresented: $showDedup) {
                if case .dedupCheck(let candidates, let imported) = vm.state {
                    DedupSheet(candidates: candidates, imported: imported, vm: vm, onDismiss: {
                        showDedup = false
                    })
                }
            }
            .onChange(of: stateTag) { _ in
                if case .dedupCheck = vm.state {
                    showDedup = true
                } else if case .ready = vm.state {
                    showDedup = false
                    onDismiss()
                }
            }
        }
    }

    private var stateTag: Int {
        switch vm.state {
        case .idle: return 0
        case .loading: return 1
        case .dedupCheck: return 2
        case .ready: return 3
        case .error: return 4
        }
    }

    @ViewBuilder
    private var communityTab: some View {
        ScrollView {
            LazyVStack(spacing: 12) {
                ForEach(communityRecipes) { recipe in
                    ChalkCard {
                        HStack {
                            Text(recipe.title).font(ChalkText.titleMedium)
                            Spacer()
                            Button("Add to My Cookbook") {
                                Task { await vm.cloneCommunity(id: recipe.id) }
                            }
                            .font(ChalkText.bodySmall)
                            .disabled(isLoading)
                        }
                    }
                }
            }
            .padding(16)
        }
    }

    @ViewBuilder
    private var urlTab: some View {
        VStack(spacing: 16) {
            ChalkTextField("Recipe URL", text: $urlText, keyboard: .URL)
                .padding(.horizontal, 16)

            if isLoading {
                ProgressView()
            } else {
                ChalkButton("Import") {
                    Task { await vm.importFromURL(urlText) }
                }
                .padding(.horizontal, 16)
                .disabled(urlText.trimmingCharacters(in: .whitespaces).isEmpty)
            }

            if case .error(let msg) = vm.state {
                Text(msg)
                    .font(ChalkText.bodySmall)
                    .foregroundColor(Chalk.error)
                    .padding(.horizontal, 16)
            }

            Spacer()
        }
        .padding(.top, 16)
    }

    private var isLoading: Bool {
        if case .loading = vm.state { return true }
        return false
    }
}

struct DedupSheet: View {
    let candidates: [DedupCandidate]
    let imported: ImportedRecipeDto
    @ObservedObject var vm: ImportRecipeViewModel
    let onDismiss: () -> Void

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    Text("Similar recipes already in your cookbook:")
                        .font(ChalkText.bodyMedium)
                        .padding(.horizontal, 16)

                    ForEach(candidates, id: \.id) { candidate in
                        ChalkCard {
                            VStack(alignment: .leading, spacing: 6) {
                                Text(candidate.title).font(ChalkText.titleMedium)
                                Text("Title match: \(Int(candidate.titleSimilarity * 100))%  Ingredient overlap: \(Int(candidate.ingredientOverlap * 100))%")
                                    .font(ChalkText.bodySmall)
                                    .foregroundColor(Chalk.ink.opacity(0.7))
                            }
                        }
                        .padding(.horizontal, 16)
                    }

                    VStack(spacing: 12) {
                        ChalkButton("Keep Both") {
                            vm.confirmImport(imported)
                            onDismiss()
                        }
                        ChalkSecondaryButton("Keep Mine") {
                            onDismiss()
                        }
                    }
                    .padding(.horizontal, 16)
                }
                .padding(.vertical, 16)
            }
            .navigationTitle("Similar Recipes Found")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { onDismiss() }
                }
            }
        }
    }
}
