import SwiftUI

struct HealthScreen: View {
    @ObservedObject var vm: HealthViewModel
    @State private var showWeightSheet = false
    @State private var showWalkSheet = false
    @State private var weightInput = ""
    @State private var milesInput = ""

    var body: some View {
        NavigationStack {
            ScrollView {
                LazyVStack(spacing: 12) {
                    StepsCard(vm: vm)
                    WeightCard(vm: vm, showSheet: $showWeightSheet)
                    WorkoutCard(vm: vm)
                    WalksCard(vm: vm, showSheet: $showWalkSheet)
                    RemindersCard(reminders: vm.careReminders)
                }
                .padding(16)
            }
            .navigationTitle("Health")
            .task { await vm.refreshSteps() }
            .sheet(isPresented: $showWeightSheet) {
                QuickEntrySheet(
                    title: "Log Weight",
                    placeholder: "lbs",
                    input: $weightInput
                ) { val in
                    if let lbs = Double(val) { vm.logWeight(lbs) }
                    showWeightSheet = false
                    weightInput = ""
                }
            }
            .sheet(isPresented: $showWalkSheet) {
                QuickEntrySheet(
                    title: "Add Walk",
                    placeholder: "miles",
                    input: $milesInput
                ) { val in
                    if let miles = Double(val) { vm.addWalk(miles: miles) }
                    showWalkSheet = false
                    milesInput = ""
                }
            }
        }
    }
}

// MARK: - Steps card

private struct StepsCard: View {
    @ObservedObject var vm: HealthViewModel

    var body: some View {
        ChalkCard {
            Text("Today").font(ChalkText.labelMedium).foregroundColor(Chalk.ink.opacity(0.6))
            HStack(alignment: .bottom, spacing: 16) {
                StatPill(label: "Steps", value: "\(vm.todaySteps)")
                StatPill(label: "Kcal", value: "\(vm.todayKcal)")
                StatPill(label: "Active min", value: "\(vm.todayActiveMin)")
                Spacer()
                Button { Task { await vm.refreshSteps() } } label: {
                    Image(systemName: "arrow.clockwise").foregroundColor(Chalk.primary)
                }
            }
        }
    }
}

// MARK: - Weight card

private struct WeightCard: View {
    @ObservedObject var vm: HealthViewModel
    @Binding var showSheet: Bool

    var body: some View {
        ChalkCard {
            HStack {
                Text("Weight").font(ChalkText.titleMedium)
                Spacer()
                ChalkButton("Log") { showSheet = true }
            }
            if !vm.weights.isEmpty {
                WeightSparkline(entries: Array(vm.weights.prefix(14).reversed()))
                    .frame(height: 48)
                    .padding(.top, 4)
                if let latest = vm.weights.first {
                    Text(String(format: "%.1f lbs", latest.weightLbs))
                        .font(ChalkText.bodySmall)
                        .foregroundColor(Chalk.ink.opacity(0.7))
                }
            } else {
                Text("No entries yet").font(ChalkText.bodySmall).foregroundColor(Chalk.ink.opacity(0.5))
            }
        }
    }
}

private struct WeightSparkline: View {
    let entries: [WeightEntry]

    var body: some View {
        GeometryReader { geo in
            let values = entries.map(\.weightLbs)
            let minV = values.min() ?? 0
            let maxV = values.max() ?? 1
            let range = max(maxV - minV, 1)
            let w = geo.size.width
            let h = geo.size.height
            let step = values.count > 1 ? w / CGFloat(values.count - 1) : w

            Path { path in
                for (i, v) in values.enumerated() {
                    let x = CGFloat(i) * step
                    let y = h - CGFloat((v - minV) / range) * h
                    if i == 0 { path.move(to: CGPoint(x: x, y: y)) }
                    else { path.addLine(to: CGPoint(x: x, y: y)) }
                }
            }
            .stroke(Chalk.primary, lineWidth: 2)
        }
    }
}

// MARK: - Workout card

private struct WorkoutCard: View {
    @ObservedObject var vm: HealthViewModel

    var body: some View {
        ChalkCard {
            HStack {
                Text("Workout").font(ChalkText.titleMedium)
                Spacer()
                Button("Regenerate") { vm.regenerate() }
                    .font(ChalkText.labelMedium)
                    .foregroundColor(Chalk.primary)
            }
            HStack(spacing: 8) {
                Picker("Equipment", selection: $vm.equipment) {
                    ForEach(Equipment.allCases, id: \.self) { Text($0.rawValue.capitalized).tag($0) }
                }
                .pickerStyle(.menu)
                Picker("Focus", selection: $vm.focus) {
                    ForEach(Focus.allCases, id: \.self) { Text($0.rawValue.replacingOccurrences(of: "_", with: " ").capitalized).tag($0) }
                }
                .pickerStyle(.menu)
            }
            .onChange(of: vm.equipment) { _ in vm.regenerate() }
            .onChange(of: vm.focus) { _ in vm.regenerate() }

            ForEach(Array(vm.workout.enumerated()), id: \.offset) { i, ex in
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(ex.name).font(ChalkText.bodyMedium)
                        Text(ex.sub).font(ChalkText.bodySmall).foregroundColor(Chalk.ink.opacity(0.6))
                    }
                    Spacer()
                    Button("Swap") { vm.swap(at: i) }
                        .font(ChalkText.labelMedium)
                        .foregroundColor(Chalk.primary)
                }
                .padding(.vertical, 2)
            }
        }
    }
}

// MARK: - Walks card

private struct WalksCard: View {
    @ObservedObject var vm: HealthViewModel
    @Binding var showSheet: Bool

    var body: some View {
        ChalkCard {
            HStack {
                Text("Walks").font(ChalkText.titleMedium)
                Spacer()
                ChalkButton("Add") { showSheet = true }
            }
            HStack(spacing: 16) {
                StatPill(label: "This week", value: "\(vm.thisWeek.walks) walks")
                StatPill(label: "Miles", value: String(format: "%.1f", vm.thisWeek.totalMiles))
                StatPill(label: "Streak", value: "\(vm.streak)d")
            }
            if vm.isGpsActive {
                HStack {
                    Text(String(format: "%.2f mi live", vm.liveMiles)).font(ChalkText.bodyMedium)
                    Spacer()
                    ChalkButton("Stop") { vm.stopGps() }
                }
                .padding(.top, 4)
            } else {
                ChalkButton("Start GPS Walk") { vm.startGps() }
                    .padding(.top, 4)
            }
        }
    }
}

// MARK: - Care reminders card

private struct RemindersCard: View {
    let reminders: [String]

    var body: some View {
        ChalkCard {
            Text("Care Reminders").font(ChalkText.titleMedium)
            ForEach(reminders, id: \.self) { r in
                HStack {
                    Image(systemName: "calendar.badge.clock").foregroundColor(Chalk.primary)
                    Text(r).font(ChalkText.bodySmall)
                }
            }
        }
    }
}

// MARK: - Shared helpers

private struct StatPill: View {
    let label: String
    let value: String

    var body: some View {
        VStack(spacing: 2) {
            Text(value).font(ChalkText.titleMedium).foregroundColor(Chalk.primary)
            Text(label).font(ChalkText.bodySmall).foregroundColor(Chalk.ink.opacity(0.6))
        }
    }
}

private struct QuickEntrySheet: View {
    let title: String
    let placeholder: String
    @Binding var input: String
    let onSave: (String) -> Void

    var body: some View {
        NavigationStack {
            Form {
                ChalkTextField(placeholder, text: $input)
                    .keyboardType(.decimalPad)
            }
            .navigationTitle(title)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { onSave("") }
                }
                ToolbarItem(placement: .primaryAction) {
                    Button("Save") { onSave(input) }
                        .disabled(input.isEmpty)
                }
            }
        }
        .presentationDetents([.medium])
    }
}
