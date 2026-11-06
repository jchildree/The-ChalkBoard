import Foundation
import GRDB
import Combine

@MainActor
final class HealthViewModel: ObservableObject {
    @Published var weights: [WeightEntry] = []
    @Published var walks: [WalkEntry] = []
    @Published var todaySteps: Int = 0
    @Published var todayKcal: Int = 0
    @Published var todayActiveMin: Int = 0
    @Published var equipment: Equipment = .none
    @Published var focus: Focus = .fullBody
    @Published var workout: [Exercise] = []
    @Published var liveMiles: Double = 0.0
    @Published var isGpsActive: Bool = false

    let careReminders: [String] = [
        "Schedule annual physical",
        "Dental checkup due",
        "Eye exam reminder",
        "Refill prescriptions",
    ]

    private let repo: HealthLogsSyncRepository
    private let hkSteps: HealthKitSteps
    private let gpsTracker: WalkGpsTracker
    private let db: AppDatabase
    private var cancellables = Set<AnyCancellable>()
    private var weightTask: Task<Void, Never>?
    private var walkTask: Task<Void, Never>?

    init(db: AppDatabase, api: ApiClient) {
        self.db = db
        self.repo = HealthLogsSyncRepository(db: db, api: api)
        self.hkSteps = HealthKitSteps()
        self.gpsTracker = WalkGpsTracker()
        workout = generateWorkout(equipment: equipment, focus: focus)

        gpsTracker.$liveMiles
            .receive(on: RunLoop.main)
            .assign(to: &$liveMiles)
        gpsTracker.$isTracking
            .receive(on: RunLoop.main)
            .assign(to: &$isGpsActive)

        startObservations()
    }

    func refreshSteps() async {
        await hkSteps.requestPermission()
        let (s, k, m) = await hkSteps.readToday()
        todaySteps = s
        todayKcal = k
        todayActiveMin = m
    }

    func logWeight(_ lbs: Double) {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let entry = WeightEntry(
            id: UUID().uuidString,
            weightLbs: lbs,
            loggedAt: now,
            updatedTs: now,
            deleted: false,
            rowVersion: 0
        )
        try? db.dbQueue.write { dbc in try entry.save(dbc) }
        try? repo.enqueueWeight(entry.id)
    }

    func addWalk(miles: Double) {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        let formatter = DateFormatter()
        formatter.dateFormat = "yyyy-MM-dd"
        formatter.timeZone = TimeZone(identifier: "UTC")
        let entry = WalkEntry(
            id: UUID().uuidString,
            day: formatter.string(from: Date()),
            miles: miles,
            loggedAt: now,
            updatedTs: now,
            deleted: false,
            rowVersion: 0
        )
        try? db.dbQueue.write { dbc in try entry.save(dbc) }
        try? repo.enqueueWalk(entry.id)
    }

    func startGps() { gpsTracker.start() }

    func stopGps() {
        let miles = gpsTracker.stop()
        if miles > 0 { addWalk(miles: miles) }
    }

    func swap(at index: Int) {
        workout = swapExercise(workout: workout, index: index, equipment: equipment, focus: focus)
    }

    func regenerate() {
        workout = generateWorkout(equipment: equipment, focus: focus)
    }

    var streak: Int {
        let days = walks.filter { !$0.deleted }.map(\.day)
        let formatter = DateFormatter()
        formatter.dateFormat = "yyyy-MM-dd"
        formatter.timeZone = TimeZone(identifier: "UTC")
        return currentStreak(days: days, today: formatter.string(from: Date()))
    }

    var thisWeek: WalkWeek {
        let active = walks.filter { !$0.deleted }
        let days = active.map(\.day)
        let miles = active.map(\.miles)
        let formatter = DateFormatter()
        formatter.dateFormat = "yyyy-MM-dd"
        formatter.timeZone = TimeZone(identifier: "UTC")
        let cal = Calendar.current
        let monday = cal.date(from: cal.dateComponents(
            [.yearForWeekOfYear, .weekOfYear], from: Date()))!
        return weekSummary(days: days, miles: miles, weekStart: formatter.string(from: monday))
    }

    private func startObservations() {
        weightTask = Task {
            let obs = ValueObservation.tracking {
                try WeightEntry.filter(Column("deleted") == false)
                    .order(Column("loggedAt").desc).fetchAll($0)
            }
            // The stream throws only on a database error; the list then keeps
            // its last values, as there is no error state to show.
            do {
                for try await rows in obs.values(in: db.dbQueue) {
                    self.weights = rows
                }
            } catch {}
        }
        walkTask = Task {
            let obs = ValueObservation.tracking {
                try WalkEntry.filter(Column("deleted") == false)
                    .order(Column("loggedAt").desc).fetchAll($0)
            }
            do {
                for try await rows in obs.values(in: db.dbQueue) {
                    self.walks = rows
                }
            } catch {}
        }
    }
}
