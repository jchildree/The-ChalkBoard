import SwiftUI

struct AppShellDestinations {
    let home: () -> AnyView
    let inbox: () -> AnyView
    let cookbook: () -> AnyView
    let calendar: () -> AnyView
    let health: () -> AnyView
}

struct AppShell: View {
    let destinations: AppShellDestinations
    @State private var tab: Tab = .home

    enum Tab: String, CaseIterable {
        case home, inbox, cookbook, calendar, health

        var label: String {
            switch self {
            case .home: return "Home"
            case .inbox: return "Inbox"
            case .cookbook: return "Cookbook"
            case .calendar: return "Calendar"
            case .health: return "Health"
            }
        }

        var systemImage: String {
            switch self {
            case .home: return "house.fill"
            case .inbox: return "envelope.fill"
            case .cookbook: return "book.fill"
            case .calendar: return "calendar"
            case .health: return "heart.fill"
            }
        }
    }

    var body: some View {
        TabView(selection: $tab) {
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
        }
    }
}

#Preview {
    AppShell(destinations: AppShellDestinations(
        home: { AnyView(ScreenScaffold(title: "Home") { Text("Home") }) },
        inbox: { AnyView(ScreenScaffold(title: "Inbox") { Text("Inbox") }) },
        cookbook: { AnyView(ScreenScaffold(title: "Cookbook") { Text("Cookbook") }) },
        calendar: { AnyView(ScreenScaffold(title: "Calendar") { Text("Calendar") }) },
        health: { AnyView(ScreenScaffold(title: "Health") { Text("Health") }) }
    ))
}
