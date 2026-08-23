import SwiftUI

private let scaleSteps: [Double] = [0.5, 1.0, 1.5, 2.0, 3.0, 4.0]

struct ShoppingScreen: View {
    let onBack: () -> Void
    @StateObject private var vm: ShoppingViewModel

    init(onBack: @escaping () -> Void, vm: ShoppingViewModel) {
        self.onBack = onBack
        _vm = StateObject(wrappedValue: vm)
    }

    var body: some View {
        ScreenScaffold(scrollable: true) {
            VStack(alignment: .leading, spacing: 12) {
                    Button("< Back", action: onBack)
                        .font(ChalkText.labelLarge)
                        .foregroundColor(Chalk.purple)
                        .frame(minHeight: 44)
                    Text("Shopping list")
                        .font(ChalkText.headlineMedium)
                        .foregroundColor(Chalk.ink)
                    ModeToggle(mode: vm.state.mode, onSelect: vm.setMode)

                    Group {
                        if vm.state.mode == .adHoc {
                            RecipePicker(
                                recipes: vm.recipes.map { ($0.id, $0.title) },
                                selected: vm.state.selectedRecipeIds,
                                onToggle: vm.toggleRecipe
                            )
                        } else {
                            RangePickers(
                                startTs: vm.state.rangeStart,
                                endTs: vm.state.rangeEnd,
                                onRange: vm.setRange
                            )
                        }
                    }

                    ScaleStepper(scale: vm.state.scale, onSelect: vm.setScale)

                    GenerateButton(enabled: !vm.state.loading, loading: vm.state.loading) {
                        vm.generate()
                    }

                    if let note = vm.state.calendarNote {
                        Text(note)
                            .font(ChalkText.labelSmall)
                            .foregroundColor(Chalk.purpleText)
                    }

                    if let err = vm.state.error {
                        Text(err)
                            .font(ChalkText.body)
                            .foregroundColor(Chalk.error)
                    }

                    if vm.state.loading {
                        Text("Building your list...")
                            .foregroundColor(Chalk.purpleText)
                    } else if let result = vm.state.result {
                        let aisleGroups: [(String, [LineItemDto])] =
                            result.aisles.map { ($0.name, $0.items) }
                            + (result.ungrouped.isEmpty ? [] : [("Other", result.ungrouped)])
                        ResultList(aisles: aisleGroups, struckThrough: vm.state.struckThrough)
                    }
                }
                .padding(.horizontal, 18)
                .padding(.vertical, 12)
            }
        }
        .onAppear { vm.refresh() }
    }
}

private struct ModeToggle: View {
    let mode: SourceMode
    let onSelect: (SourceMode) -> Void

    var body: some View {
        HStack(spacing: 8) {
            Pill(label: "Recipes", selected: mode == .adHoc) { onSelect(.adHoc) }
            Pill(label: "Calendar", selected: mode == .calendar) { onSelect(.calendar) }
        }
    }
}

private struct Pill: View {
    let label: String
    let selected: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(label)
                .font(ChalkText.labelLarge)
                .foregroundColor(selected ? .white : Chalk.purpleText)
                .frame(maxWidth: .infinity, minHeight: 44)
                .background(selected ? Chalk.purple : Chalk.purpleWash)
                .cornerRadius(20)
        }
    }
}

private struct RecipePicker: View {
    let recipes: [(String, String)]
    let selected: Set<String>
    let onToggle: (String) -> Void

    var body: some View {
        if recipes.isEmpty {
            Text("Add recipes first to build a list.")
                .foregroundColor(Chalk.purpleText)
        } else {
            VStack(spacing: 6) {
                ForEach(recipes, id: \.0) { (id, title) in
                    let isSelected = selected.contains(id)
                    Button { onToggle(id) } label: {
                        HStack(spacing: 10) {
                            Text(isSelected ? "[x]" : "[ ]")
                                .foregroundColor(Chalk.purple)
                            Text(title)
                                .foregroundColor(Chalk.ink)
                            Spacer()
                        }
                        .frame(minHeight: 44)
                        .padding(.horizontal, 14)
                        .background(isSelected ? Chalk.purpleWash : Color.clear)
                        .cornerRadius(12)
                        .overlay(RoundedRectangle(cornerRadius: 12).stroke(Chalk.border, lineWidth: 1))
                    }
                }
            }
        }
    }
}

private struct RangePickers: View {
    let startTs: Int64?
    let endTs: Int64?
    let onRange: (Int64?, Int64?) -> Void

    @State private var picking: String? = nil

    var body: some View {
        HStack(spacing: 8) {
            DateField(label: "Start", ts: startTs) { picking = "start" }
            DateField(label: "End", ts: endTs) { picking = "end" }
        }
        .sheet(item: $picking) { active in
            DatePickerSheet(
                initial: active == "start" ? startTs : endTs
            ) { chosen in
                if active == "start" {
                    onRange(chosen, endTs)
                } else {
                    onRange(startTs, chosen)
                }
                picking = nil
            } onCancel: {
                picking = nil
            }
        }
    }
}

private struct DateField: View {
    let label: String
    let ts: Int64?
    let onTap: () -> Void

    var body: some View {
        Button(action: onTap) {
            VStack(alignment: .leading, spacing: 2) {
                Text(label)
                    .font(ChalkText.labelSmall)
                    .foregroundColor(Chalk.purpleText)
                Text(ts.map { formatShoppingDate($0) } ?? "Pick date")
                    .foregroundColor(Chalk.ink)
            }
            .frame(maxWidth: .infinity, minHeight: 44, alignment: .leading)
            .padding(12)
            .background(Chalk.purpleWash)
            .cornerRadius(12)
            .overlay(RoundedRectangle(cornerRadius: 12).stroke(Chalk.border, lineWidth: 1))
        }
    }
}

private struct DatePickerSheet: View {
    let initial: Int64?
    let onConfirm: (Int64) -> Void
    let onCancel: () -> Void

    @State private var picked: Date

    init(initial: Int64?, onConfirm: @escaping (Int64) -> Void, onCancel: @escaping () -> Void) {
        self.initial = initial
        self.onConfirm = onConfirm
        self.onCancel = onCancel
        let date = initial.map { Date(timeIntervalSince1970: TimeInterval($0) / 1000) } ?? Date()
        _picked = State(initialValue: date)
    }

    var body: some View {
        VStack(spacing: 16) {
            DatePicker("", selection: $picked, displayedComponents: .date)
                .datePickerStyle(.graphical)
                .tint(Chalk.purple)
            HStack {
                Button("Cancel", action: onCancel).foregroundColor(Chalk.purpleText)
                Spacer()
                Button("OK") {
                    onConfirm(Int64(picked.timeIntervalSince1970 * 1000))
                }
                .foregroundColor(Chalk.purple)
            }
            .padding(.horizontal, 24)
        }
        .padding()
    }
}

private struct ScaleStepper: View {
    let scale: Double
    let onSelect: (Double) -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("Scale")
                .font(ChalkText.labelSmall)
                .foregroundColor(Chalk.purpleText)
            HStack(spacing: 6) {
                ForEach(scaleSteps, id: \.self) { step in
                    Pill(label: formatScaleLabel(step), selected: step == scale) { onSelect(step) }
                }
            }
        }
    }
}

private struct GenerateButton: View {
    let enabled: Bool
    let loading: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(loading ? "Working..." : "Generate list")
                .font(ChalkText.labelLarge)
                .foregroundColor(.white)
                .frame(maxWidth: .infinity, minHeight: 44)
                .background(enabled ? Chalk.purple : Chalk.purpleMid)
                .cornerRadius(24)
        }
        .disabled(!enabled)
    }
}

private struct ResultList: View {
    let aisles: [(String, [LineItemDto])]
    let struckThrough: Set<String>

    var body: some View {
        if aisles.isEmpty {
            Text("Nothing to buy.")
                .foregroundColor(Chalk.purpleText)
        } else {
            VStack(alignment: .leading, spacing: 12) {
                ForEach(aisles, id: \.0) { (aisleName, items) in
                    Text(aisleName)
                        .font(ChalkText.headline)
                        .foregroundColor(Chalk.ink)
                    ForEach(items, id: \.name) { line in
                        let struck = struckThrough.contains(line.name)
                        Text(formatShoppingLine(line))
                            .font(ChalkText.body)
                            .foregroundColor(struck ? Chalk.purpleText : Chalk.ink)
                            .strikethrough(struck)
                            .padding(.leading, 8)
                    }
                }
            }
        }
    }
}

func formatShoppingLine(_ line: LineItemDto) -> String {
    let qty = formatShoppingQty(line.quantity)
    let unit = line.unit.trimmingCharacters(in: .whitespaces)
    return unit.isEmpty ? "\(qty) \(line.name)" : "\(qty) \(unit) \(line.name)"
}

func formatShoppingQty(_ qty: Double) -> String {
    qty == qty.rounded() && !qty.isInfinite ? String(Int(qty)) : String(qty)
}

private func formatShoppingDate(_ ts: Int64) -> String {
    let date = Date(timeIntervalSince1970: TimeInterval(ts) / 1000)
    let fmt = DateFormatter()
    fmt.dateFormat = "MMM d"
    return fmt.string(from: date)
}

private func formatScaleLabel(_ scale: Double) -> String {
    scale == scale.rounded() && !scale.isInfinite ? "\(Int(scale))x" : "\(scale)x"
}
