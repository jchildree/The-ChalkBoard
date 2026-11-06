import SwiftUI

struct ProjectsScreen: View {
    @StateObject var vm: ProjectsViewModel
    @State private var newStepName = ""
    @State private var newSupplyName = ""
    @State private var showNewProject = false
    @State private var newProjectName = ""
    @State private var newProjectKind = "project"
    @State private var newProjectStart = ""
    @State private var newProjectEnd = ""

    var body: some View {
        ScreenScaffold(title: "Projects") {
            ScrollView {
                VStack(alignment: .leading, spacing: 16) {
                    if vm.projects.count > 1 {
                        chipSwitcher
                    }

                    if let project = vm.selectedProject {
                        headerCard(project)
                        stepsSection(project)
                        suppliesSection
                    } else {
                        Text("No project selected")
                            .foregroundColor(.secondary)
                            .padding(.horizontal)
                    }

                    if showNewProject {
                        newProjectForm
                    } else {
                        Button("+ New Project") { showNewProject = true }
                            .padding(.horizontal)
                    }
                }
                .padding(.vertical)
            }
        }
        .alert("Error", isPresented: Binding(
            get: { vm.error != nil },
            set: { if !$0 { vm.error = nil } }
        )) {
            Button("OK", role: .cancel) { vm.error = nil }
        } message: {
            Text(vm.error ?? "")
        }
    }

    private var chipSwitcher: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(vm.projects, id: \.id) { project in
                    let selected = project.id == vm.selectedProjectId
                    Button(project.name) { vm.selectProject(id: project.id) }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 6)
                        .background(selected ? Color("ChalkPurple") : Color("ChalkPurpleWash"))
                        .foregroundColor(selected ? .white : Color("ChalkPurpleText"))
                        .clipShape(Capsule())
                }
            }
            .padding(.horizontal)
        }
    }

    private func headerCard(_ project: Project) -> some View {
        ChalkCard {
            VStack(alignment: .leading, spacing: 6) {
                Text(project.kind == "vacation" ? "FAMILY VACATION" : "FAMILY PROJECT")
                    .font(.caption).fontWeight(.heavy)
                    .foregroundColor(Color("ChalkPurpleText"))
                Text(project.name).font(.headline)
                if project.kind == "vacation", let range = dateRange(project.startDate, project.endDate) {
                    Text(range).font(.subheadline).foregroundColor(.secondary)
                }
                ProgressView(value: vm.progress)
                    .tint(Color("ChalkPurple"))
                HStack {
                    Text(vm.progressText)
                    Spacer()
                    Text(vm.budgetText)
                }
                .font(.caption)
                .foregroundColor(.secondary)
            }
        }
        .padding(.horizontal)
    }

    private func stepsSection(_ project: Project) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(project.kind == "vacation" ? "ITINERARY" : "STEPS")
                .font(.caption).fontWeight(.heavy)
                .foregroundColor(Color("ChalkPurpleText"))
                .padding(.horizontal)

            ForEach(vm.steps, id: \.id) { step in
                StepRow(step: step, onToggle: { vm.toggleStep(step) })
            }

            HStack {
                ChalkTextField("Add step", text: $newStepName)
                ChalkButton("Add") {
                    guard !newStepName.isEmpty else { return }
                    vm.addStep(name: newStepName)
                    newStepName = ""
                }
            }
            .padding(.horizontal)
        }
    }

    private var suppliesSection: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(vm.selectedProject?.kind == "vacation" ? "PACKING LIST" : "SUPPLIES")
                .font(.caption).fontWeight(.heavy)
                .foregroundColor(Color("ChalkPurpleText"))
                .padding(.horizontal)

            ForEach(vm.supplies, id: \.id) { supply in
                SupplyRow(supply: supply, onPush: { vm.pushSupplyToGrocery(supply) })
            }

            HStack {
                ChalkTextField("Add supply", text: $newSupplyName)
                ChalkButton("Add") {
                    guard !newSupplyName.isEmpty else { return }
                    vm.addSupply(name: newSupplyName)
                    newSupplyName = ""
                }
            }
            .padding(.horizontal)
        }
    }

    private var newProjectForm: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("NEW").font(.caption).fontWeight(.heavy)
                .foregroundColor(Color("ChalkPurpleText"))

            HStack(spacing: 8) {
                KindChip(label: "Project", selected: newProjectKind == "project") {
                    newProjectKind = "project"
                }
                KindChip(label: "Vacation", selected: newProjectKind == "vacation") {
                    newProjectKind = "vacation"
                }
            }

            ChalkTextField("Name", text: $newProjectName)

            if newProjectKind == "vacation" {
                ChalkTextField("Start date (YYYY-MM-DD)", text: $newProjectStart)
                ChalkTextField("End date (YYYY-MM-DD)", text: $newProjectEnd)
            }

            HStack {
                ChalkButton("Create") {
                    guard !newProjectName.isEmpty else { return }
                    vm.createProject(
                        name: newProjectName,
                        kind: newProjectKind,
                        startDate: newProjectKind == "vacation" ? newProjectStart : nil,
                        endDate: newProjectKind == "vacation" ? newProjectEnd : nil
                    )
                    newProjectName = ""
                    newProjectStart = ""
                    newProjectEnd = ""
                    showNewProject = false
                }
                Button("Cancel") { showNewProject = false }
                    .foregroundColor(.secondary)
            }
        }
        .padding(.horizontal)
    }
}

// MARK: - Subviews

private struct StepRow: View {
    let step: ProjectStep
    let onToggle: () -> Void

    var body: some View {
        Button(action: onToggle) {
            HStack {
                Image(systemName: step.done ? "checkmark.square.fill" : "square")
                    .foregroundColor(step.done ? Color("ChalkPurple") : Color("ChalkBorder"))
                VStack(alignment: .leading, spacing: 2) {
                    Text(step.name)
                        .strikethrough(step.done)
                    if !step.note.isEmpty {
                        Text(step.note).font(.caption).foregroundColor(.secondary)
                    }
                }
                Spacer()
            }
            .padding(.horizontal)
        }
        .buttonStyle(.plain)
    }
}

private struct SupplyRow: View {
    let supply: ProjectSupplyItem
    let onPush: () -> Void

    var body: some View {
        HStack {
            Text(supply.name)
            Spacer()
            Text("\(supply.quantity)").foregroundColor(.secondary)
            Button("Add to Groceries", action: onPush)
                .controlSize(.small)
                .buttonStyle(.bordered)
                .disabled(supply.groceryItemId != nil)
        }
        .padding(.horizontal)
    }
}

private struct KindChip: View {
    let label: String
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(label, action: action)
            .padding(.horizontal, 12)
            .padding(.vertical, 6)
            .background(selected ? Color("ChalkPurple") : Color("ChalkPurpleWash"))
            .foregroundColor(selected ? .white : Color("ChalkPurpleText"))
            .clipShape(Capsule())
    }
}

// MARK: - Helpers

/// Formats cents as USD, e.g. 1250 -> "$12.50". Shared with ProjectsViewModel.
func dollars(_ cents: Int64) -> String {
    let formatter = NumberFormatter()
    formatter.numberStyle = .currency
    formatter.currencyCode = "USD"
    return formatter.string(from: NSNumber(value: Double(cents) / 100)) ?? "$0.00"
}

private func dateRange(_ start: String?, _ end: String?) -> String? {
    guard let s = start, let e = end, !s.isEmpty, !e.isEmpty else { return nil }
    return "\(formatDate(s)) - \(formatDate(e))"
}

private func formatDate(_ iso: String?) -> String {
    guard let iso, !iso.isEmpty else { return "" }
    let formatter = DateFormatter()
    formatter.dateFormat = "yyyy-MM-dd"
    guard let date = formatter.date(from: iso) else { return iso }
    formatter.dateFormat = "MMM d, yyyy"
    return formatter.string(from: date)
}
