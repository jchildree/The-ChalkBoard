import SwiftUI
import GRDB

private let mealTypes = ["breakfast", "lunch", "dinner", "snack"]
private let dayLabels = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"]

struct MealPlanView: View {
    @ObservedObject var vm: MealPlanViewModel
    @State private var pickerTarget: (Date, String)? = nil

    var body: some View {
        VStack(spacing: 0) {
            weekHeader
            dayHeaderRow
            ScrollView {
                VStack(spacing: 2) {
                    ForEach(mealTypes, id: \.self) { mealType in
                        mealRow(mealType: mealType)
                    }
                }
                .padding(.horizontal, 4)
            }
            addToShoppingButton
        }
        .sheet(isPresented: Binding(
            get: { pickerTarget != nil },
            set: { if !$0 { pickerTarget = nil } }
        )) {
            if let (date, mealType) = pickerTarget {
                RecipePickerSheet(recipes: vm.state.recipes) { recipeId in
                    vm.addEntry(recipeId: recipeId, date: date, mealType: mealType)
                    pickerTarget = nil
                }
                .presentationDetents([.medium, .large])
            }
        }
    }

    private var weekHeader: some View {
        HStack {
            Button(action: vm.previousWeek) {
                Image(systemName: "chevron.left")
                    .frame(minWidth: 44, minHeight: 44)
            }
            Spacer()
            Text(weekRangeLabel)
                .font(ChalkText.navLabel)
            Spacer()
            Button(action: vm.nextWeek) {
                Image(systemName: "chevron.right")
                    .frame(minWidth: 44, minHeight: 44)
            }
        }
        .padding(.horizontal, 8)
    }

    private var dayHeaderRow: some View {
        HStack(spacing: 2) {
            Text("")
                .frame(maxWidth: .infinity)
            ForEach(dayLabels, id: \.self) { label in
                Text(label)
                    .font(.caption2)
                    .frame(maxWidth: .infinity)
            }
        }
        .padding(.horizontal, 4)
    }

    private func mealRow(mealType: String) -> some View {
        HStack(spacing: 2) {
            Text(mealType.prefix(1).uppercased() + mealType.dropFirst())
                .font(.caption2)
                .frame(maxWidth: .infinity, alignment: .leading)
            ForEach(0..<7, id: \.self) { offset in
                let date = Calendar.current.date(byAdding: .day, value: offset, to: vm.state.weekStart) ?? vm.state.weekStart
                let dateStr = isoDate(date)
                let entry = vm.state.entries.first { $0.plannedDate == dateStr && $0.mealType == mealType }
                let recipe = entry.flatMap { e in vm.state.recipes.first { $0.id == e.recipeId } }

                MealCell(title: recipe?.title) {
                    pickerTarget = (date, mealType)
                } onLongPress: {
                    if let e = entry { vm.removeEntry(id: e.id) }
                }
            }
        }
    }

    private var addToShoppingButton: some View {
        VStack(spacing: 4) {
            Button(action: vm.addToShoppingList) {
                Text("Add to Shopping List")
                    .frame(maxWidth: .infinity, minHeight: 44)
            }
            .buttonStyle(.borderedProminent)
            .tint(Chalk.purple)
            .disabled(vm.state.loading)
            .padding(.horizontal, 16)
            .padding(.bottom, 8)

            if let err = vm.state.error {
                Text(err)
                    .font(.caption)
                    .foregroundColor(.red)
                    .padding(.horizontal, 16)
            }
        }
    }

    private var weekRangeLabel: String {
        let fmt = DateFormatter()
        fmt.dateFormat = "MMM d"
        let end = Calendar.current.date(byAdding: .day, value: 6, to: vm.state.weekStart) ?? vm.state.weekStart
        let endFmt = DateFormatter()
        endFmt.dateFormat = "MMM d, yyyy"
        return "\(fmt.string(from: vm.state.weekStart)) - \(endFmt.string(from: end))"
    }
}

private struct MealCell: View {
    let title: String?
    let onTap: () -> Void
    let onLongPress: () -> Void

    var body: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 4)
                .fill(title != nil ? Chalk.purple.opacity(0.08) : Color.clear)
            RoundedRectangle(cornerRadius: 4)
                .strokeBorder(Color.secondary.opacity(0.3), lineWidth: 0.5)
            Text(title ?? "+")
                .font(.system(size: 9))
                .foregroundColor(title != nil ? .primary : .secondary)
                .multilineTextAlignment(.center)
                .lineLimit(2)
                .padding(2)
        }
        .frame(maxWidth: .infinity)
        .aspectRatio(1, contentMode: .fit)
        .frame(minWidth: 44, minHeight: 44)
        .onTapGesture(perform: onTap)
        .onLongPressGesture(perform: onLongPress)
    }
}

private struct RecipePickerSheet: View {
    let recipes: [Recipe]
    let onPick: (String) -> Void

    var body: some View {
        NavigationStack {
            List(recipes, id: \.id) { recipe in
                Button(recipe.title) { onPick(recipe.id) }
                    .frame(minHeight: 44)
            }
            .navigationTitle("Pick a recipe")
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}

private func isoDate(_ date: Date) -> String {
    let fmt = DateFormatter()
    fmt.dateFormat = "yyyy-MM-dd"
    fmt.locale = Locale(identifier: "en_US_POSIX")
    return fmt.string(from: date)
}
