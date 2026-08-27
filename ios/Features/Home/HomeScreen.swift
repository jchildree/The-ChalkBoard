import SwiftUI

struct HomeScreen: View {
    @ObservedObject var vm: HomeViewModel
    let switchTab: (AppShell.Tab) -> Void

    var body: some View {
        ScreenScaffold(scrollable: true) {
            VStack(alignment: .leading, spacing: 24) {
                Text(greeting)
                    .font(ChalkText.display)
                    .foregroundColor(Chalk.purple)
                    .frame(maxWidth: .infinity, alignment: .leading)

                if let tonight = vm.tonight {
                    TonightCard(tonight: tonight)
                }

                RemindersSection(reminders: vm.reminders, expanded: $vm.expanded)

                QuickActionGrid(switchTab: switchTab)
            }
            .padding(.vertical, 16)
        }
        .onAppear { Task { await vm.refresh() } }
    }

    private var greeting: String {
        let hour = Calendar.current.component(.hour, from: Date())
        if hour < 12 { return "Good morning" }
        if hour < 17 { return "Good afternoon" }
        return "Good evening"
    }
}

private struct TonightCard: View {
    let tonight: TonightDinner

    var body: some View {
        ChalkCard {
            VStack(alignment: .leading, spacing: 8) {
                Text("Tonight")
                    .font(ChalkText.labelLarge)
                    .foregroundColor(Chalk.purpleText)
                Text(tonight.title)
                    .font(ChalkText.bodyLarge)
                    .foregroundColor(Chalk.ink)
                HStack(spacing: 16) {
                    Label("\(tonight.minutes) min", systemImage: "clock")
                    Label("\(tonight.matchPercent)% match", systemImage: "checkmark.circle")
                }
                .font(ChalkText.body)
                .foregroundColor(Chalk.purpleText)
                if !tonight.allergens.isEmpty {
                    Text("Allergens: \(tonight.allergens.joined(separator: ", "))")
                        .font(ChalkText.body)
                        .foregroundColor(Chalk.purpleText)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(4)
        }
    }
}

private struct RemindersSection: View {
    let reminders: [Reminder]
    @Binding var expanded: Bool

    private var visible: [Reminder] {
        expanded ? reminders : Array(reminders.prefix(3))
    }

    var body: some View {
        if !reminders.isEmpty {
            VStack(alignment: .leading, spacing: 8) {
                Text("Reminders")
                    .font(ChalkText.labelLarge)
                    .foregroundColor(Chalk.purpleText)
                ForEach(visible, id: \.id) { reminder in
                    HStack(spacing: 10) {
                        Image(systemName: reminder.icon)
                            .foregroundColor(Chalk.purple)
                        Text(reminder.text)
                            .font(ChalkText.body)
                            .foregroundColor(Chalk.ink)
                    }
                }
                if reminders.count > 3 {
                    Button {
                        expanded.toggle()
                    } label: {
                        HStack(spacing: 4) {
                            Text(expanded ? "Show less" : "Show all \(reminders.count)")
                                .font(ChalkText.body)
                                .foregroundColor(Chalk.purpleText)
                            Image(systemName: expanded ? "chevron.up" : "chevron.down")
                                .foregroundColor(Chalk.purpleText)
                        }
                    }
                }
            }
        }
    }
}

private let quickActions: [(String, String, AppShell.Tab)] = [
    ("Scan receipt", "doc.text.viewfinder", .inbox),
    ("Add doc", "doc.badge.plus", .inbox),
    ("Add task", "checkmark.circle.badge.plus", .calendar),
    ("Plan meal", "fork.knife", .shopping),
    ("Add event", "calendar.badge.plus", .calendar),
    ("Ask Chalky", "bubble.left", .chalky),
]

private struct QuickActionGrid: View {
    let switchTab: (AppShell.Tab) -> Void
    private let columns = [GridItem(.flexible()), GridItem(.flexible())]

    var body: some View {
        LazyVGrid(columns: columns, spacing: 12) {
            ForEach(quickActions, id: \.0) { label, icon, tab in
                Button {
                    switchTab(tab)
                } label: {
                    VStack(spacing: 8) {
                        Image(systemName: icon)
                            .font(.title2)
                            .foregroundColor(Chalk.purple)
                        Text(label)
                            .font(ChalkText.body)
                            .foregroundColor(Chalk.ink)
                            .multilineTextAlignment(.center)
                    }
                    .frame(maxWidth: .infinity, minHeight: 80)
                    .background(Chalk.surface)
                    .clipShape(RoundedRectangle(cornerRadius: ChalkShape.cornerLarge))
                    .overlay(
                        RoundedRectangle(cornerRadius: ChalkShape.cornerLarge)
                            .stroke(Chalk.border, lineWidth: 1)
                    )
                }
            }
        }
    }
}
