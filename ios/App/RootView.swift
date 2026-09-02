import SwiftUI

struct RootView: View {
    @ObservedObject var auth: AuthViewModel

    let db: AppDatabase
    let calendarSyncRepo: CalendarSyncRepository

    @ObservedObject var homeVM: HomeViewModel
    @ObservedObject var inboxVM: InboxViewModel
    @ObservedObject var cookbookVM: CookbookViewModel
    @ObservedObject var healthVM: HealthViewModel
    @ObservedObject var projectsVM: ProjectsViewModel
    @ObservedObject var settingsVM: SettingsViewModel
    @ObservedObject var shoppingVM: ShoppingViewModel
    @ObservedObject var chalkyVM: ChalkyViewModel
    @ObservedObject var mealPlanVM: MealPlanViewModel

    @State private var selectedTab: AppShell.Tab = .home

    var body: some View {
        if auth.isLoggedIn {
            AppShell(
                destinations: AppShellDestinations(
                    home: { AnyView(HomeScreen(vm: homeVM, switchTab: { selectedTab = $0 })) },
                    inbox: { AnyView(InboxScreen(vm: inboxVM)) },
                    cookbook: { AnyView(CookbookScreen(vm: cookbookVM)) },
                    calendar: { AnyView(CalendarScreen(repo: calendarSyncRepo, db: db)) },
                    health: { AnyView(HealthScreen(vm: healthVM)) },
                    projects: { AnyView(ProjectsScreen(vm: projectsVM)) },
                    settings: { AnyView(SettingsScreen(onBack: {}, vm: settingsVM)) },
                    shopping: { AnyView(ShoppingScreen(onBack: {}, vm: shoppingVM)) },
                    chalky: { AnyView(ChalkyScreen(vm: chalkyVM)) },
                    mealPlan: { AnyView(MealPlanView(vm: mealPlanVM)) }
                ),
                selectedTab: $selectedTab
            )
        } else {
            AuthFlow(model: auth)
        }
    }
}
