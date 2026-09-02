import SwiftUI

@main
struct ChalkboardApp: App {
    private let db: AppDatabase
    private let calendarSyncRepo: CalendarSyncRepository

    @StateObject private var auth: AuthViewModel
    @StateObject private var homeVM: HomeViewModel
    @StateObject private var inboxVM: InboxViewModel
    @StateObject private var cookbookVM: CookbookViewModel
    @StateObject private var healthVM: HealthViewModel
    @StateObject private var projectsVM: ProjectsViewModel
    @StateObject private var settingsVM: SettingsViewModel
    @StateObject private var shoppingVM: ShoppingViewModel
    @StateObject private var chalkyVM: ChalkyViewModel
    @StateObject private var mealPlanVM: MealPlanViewModel
    @StateObject private var syncScheduler: SyncScheduler

    init() {
        let tokens = KeychainTokenStore()
        let api = ApiClient(tokens: tokens)

        let db = try! AppDatabase.onDisk()
        self.db = db

        let dinnerPins = DinnerPinStore(db: db)
        let recipeRepo = RecipeSyncRepository(db: db, api: api)
        let requestSync = RequestSyncRepository(db: db, api: api)
        let calendarSync = CalendarSyncRepository(db: db, api: api)
        let projectSync = ProjectSyncRepository(db: db, api: api)
        let healthSync = HealthLogsSyncRepository(db: db, api: api)
        let items = ItemsStore(db: db)
        self.calendarSyncRepo = calendarSync

        _auth = StateObject(wrappedValue: AuthViewModel(api: api, tokens: tokens))
        _homeVM = StateObject(wrappedValue: HomeViewModel(db: db, dinnerPinStore: dinnerPins))
        _inboxVM = StateObject(wrappedValue: InboxViewModel(db: db, sync: requestSync, api: api, items: items))
        _cookbookVM = StateObject(wrappedValue: CookbookViewModel(db: db, recipes: recipeRepo, pins: dinnerPins, api: api))
        _healthVM = StateObject(wrappedValue: HealthViewModel(db: db, api: api))
        _projectsVM = StateObject(wrappedValue: ProjectsViewModel(db: db, sync: projectSync, items: items))
        _settingsVM = StateObject(wrappedValue: SettingsViewModel(repo: EntitlementRepository(api: api), prefs: SettingsPrefs()))
        _shoppingVM = StateObject(wrappedValue: ShoppingViewModel(api: api, recipeRepo: recipeRepo, pins: dinnerPins, db: db))
        _chalkyVM = StateObject(wrappedValue: ChalkyViewModel(api: api, db: db))
        _mealPlanVM = StateObject(wrappedValue: MealPlanViewModel(repo: MealPlanRepository(db: db, api: api), db: db))
        _syncScheduler = StateObject(wrappedValue: SyncScheduler([recipeRepo, requestSync, calendarSync, projectSync, healthSync]))
    }

    var body: some Scene {
        WindowGroup {
            RootView(
                auth: auth,
                db: db,
                calendarSyncRepo: calendarSyncRepo,
                homeVM: homeVM,
                inboxVM: inboxVM,
                cookbookVM: cookbookVM,
                healthVM: healthVM,
                projectsVM: projectsVM,
                settingsVM: settingsVM,
                shoppingVM: shoppingVM,
                chalkyVM: chalkyVM,
                mealPlanVM: mealPlanVM
            )
        }
    }
}
