import SwiftUI

struct RootView: View {
    @ObservedObject var auth: AuthViewModel

    var body: some View {
        if auth.isLoggedIn {
            MainTabView(onLogout: auth.logout)
        } else {
            AuthFlow(model: auth)
        }
    }
}

struct MainTabView: View {
    let onLogout: () -> Void

    var body: some View {
        TabView {
            placeholder("Home").tabItem { Text("Home") }
            placeholder("Inbox").tabItem { Text("Inbox") }
            placeholder("Cookbook").tabItem { Text("Cookbook") }
            placeholder("Calendar").tabItem { Text("Calendar") }
            placeholder("Health").tabItem { Text("Health") }
        }
        .tint(Chalk.purple)
    }

    private func placeholder(_ title: String) -> some View {
        VStack(spacing: 12) {
            Text(title).font(ChalkText.headline).foregroundColor(Chalk.ink)
            Text("Coming in a later iOS plan.").font(ChalkText.body).foregroundColor(Chalk.purpleText)
            Button("Log out", action: onLogout).foregroundColor(Chalk.purple)
        }
    }
}
