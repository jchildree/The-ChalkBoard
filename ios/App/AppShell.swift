import SwiftUI

struct AppShellDestinations {
    let home: () -> AnyView
    let inbox: () -> AnyView
    let cookbook: () -> AnyView
    let calendar: () -> AnyView
    let health: () -> AnyView
    let projects: () -> AnyView
    let settings: () -> AnyView
    let shopping: () -> AnyView
    let chalky: () -> AnyView
    let mealPlan: () -> AnyView
}

struct AppShell: View {
    let destinations: AppShellDestinations
    @Binding var selectedTab: Tab

    enum Tab: String, CaseIterable {
        case home, inbox, cookbook, calendar, health, projects, settings, shopping, chalky, mealPlan

        var label: String {
            switch self {
            case .home: return "Home"
            case .inbox: return "Inbox"
            case .cookbook: return "Cookbook"
            case .calendar: return "Calendar"
            case .health: return "Health"
            case .projects: return "Projects"
            case .settings: return "Settings"
            case .shopping: return "Shopping"
            case .chalky: return "Chalky"
            case .mealPlan: return "Meal Plan"
            }
        }

        var systemImage: String {
            switch self {
            case .home: return "house.fill"
            case .inbox: return "envelope.fill"
            case .cookbook: return "book.fill"
            case .calendar: return "calendar"
            case .health: return "heart.fill"
            case .projects: return "folder.fill"
            case .settings: return "gearshape.fill"
            case .shopping: return "cart.fill"
            case .chalky: return "bubble.left.and.bubble.right.fill"
            case .mealPlan: return "fork.knife"
            }
        }
    }

    var body: some View {
        TabView(selection: $selectedTab) {
            ForEach(Tab.allCases, id: \.self) { t in
                view(for: t)
                    .tabItem {
                        Label {
                            Text(t.label).font(ChalkText.navLabel)
                        } icon: {
                            Image(systemName: t.systemImage)
                        }
                    }
                    .tag(t)
            }
        }
        .tint(Chalk.purple)
    }

    @ViewBuilder
    private func view(for tab: Tab) -> some View {
        switch tab {
        case .home: destinations.home()
        case .inbox: destinations.inbox()
        case .cookbook: destinations.cookbook()
        case .calendar: destinations.calendar()
        case .health: destinations.health()
        case .projects: destinations.projects()
        case .settings: destinations.settings()
        case .shopping: destinations.shopping()
        case .chalky: destinations.chalky()
        case .mealPlan: destinations.mealPlan()
        }
    }
}

#Preview {
    AppShell(
        destinations: AppShellDestinations(
            home: { AnyView(ScreenScaffold(title: "Home") { Text("Home") }) },
            inbox: { AnyView(ScreenScaffold(title: "Inbox") { Text("Inbox") }) },
            cookbook: { AnyView(ScreenScaffold(title: "Cookbook") { Text("Cookbook") }) },
            calendar: { AnyView(ScreenScaffold(title: "Calendar") { Text("Calendar") }) },
            health: { AnyView(ScreenScaffold(title: "Health") { Text("Health") }) },
            projects: { AnyView(ScreenScaffold(title: "Projects") { Text("Projects") }) },
            settings: { AnyView(ScreenScaffold(title: "Settings") { Text("Settings") }) },
            shopping: { AnyView(ScreenScaffold(title: "Shopping") { Text("Shopping") }) },
            chalky: { AnyView(ScreenScaffold(title: "Chalky") { Text("Chalky") }) },
            mealPlan: { AnyView(ScreenScaffold(title: "Meal Plan") { Text("Meal Plan") }) }
        ),
        selectedTab: .constant(.home)
    )
}
