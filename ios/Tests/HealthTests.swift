import XCTest
import GRDB
@testable import Chalkboard

final class HealthTests: XCTestCase {

    // MARK: - WorkoutGenerator

    func test_generateWorkout_allNinePairs() {
        for equipment in Equipment.allCases {
            for focus in Focus.allCases {
                let workout = generateWorkout(equipment: equipment, focus: focus)
                XCTAssertFalse(workout.isEmpty, "\(equipment)/\(focus) returned empty workout")
            }
        }
    }

    func test_swapExercise_replacesSlot() {
        let workout = generateWorkout(equipment: .none, focus: .lowerBody)
        let swapped = swapExercise(workout: workout, index: 0, equipment: .none, focus: .lowerBody)
        XCTAssertNotEqual(swapped[0].name, workout[0].name)
        XCTAssertEqual(swapped.count, workout.count)
    }

    func test_swapExercise_outOfRange_unchanged() {
        let workout = generateWorkout(equipment: .none, focus: .lowerBody)
        let result = swapExercise(workout: workout, index: 99, equipment: .none, focus: .lowerBody)
        XCTAssertEqual(result, workout)
    }

    // MARK: - WalkStreak

    func test_currentStreak_consecutive() {
        let days = ["2024-01-01", "2024-01-02", "2024-01-03"]
        XCTAssertEqual(currentStreak(days: days, today: "2024-01-03"), 3)
    }

    func test_currentStreak_todayMissing_usesYesterday() {
        let days = ["2024-01-01", "2024-01-02"]
        XCTAssertEqual(currentStreak(days: days, today: "2024-01-03"), 2)
    }

    func test_currentStreak_gap_breaks() {
        let days = ["2024-01-01", "2024-01-03"]
        XCTAssertEqual(currentStreak(days: days, today: "2024-01-03"), 1)
    }

    func test_currentStreak_empty() {
        XCTAssertEqual(currentStreak(days: [], today: "2024-01-03"), 0)
    }

    func test_weekSummary_countsWindowOnly() {
        let days = ["2024-01-08", "2024-01-09", "2024-01-15"]
        let miles = [2.0, 3.0, 1.0]
        let result = weekSummary(days: days, miles: miles, weekStart: "2024-01-08")
        XCTAssertEqual(result.walks, 2)
        XCTAssertEqual(result.totalMiles, 5.0, accuracy: 0.001)
    }

    // MARK: - HealthLogsSyncRepository

    func test_syncRepo_dualCursorMerge() async throws {
        let walkId = "w1"
        let weightId = "wt1"
        let json = """
        {"cursor_walks":5,"cursor_weights":7,\
        "walks":[{"id":"\(walkId)","day":"2024-01-10","miles":2.5,\
        "logged_at":1000,"updated_ts":1000,"deleted":false,"row_version":1}],\
        "weights":[{"id":"\(weightId)","weight_lbs":165.5,\
        "logged_at":1000,"updated_ts":1000,"deleted":false,"row_version":1}]}
        """
        StubURLProtocol.response = (200, Data(json.utf8))
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [StubURLProtocol.self]
        let db = try AppDatabase.inMemory(migrations: [HealthSchema.migration])
        let api = ApiClient(tokens: InMemoryTokenStore(), session: URLSession(configuration: config))
        let repo = HealthLogsSyncRepository(db: db, api: api)

        _ = try await repo.sync()

        let walks = try await db.dbQueue.read { try WalkEntry.fetchAll($0) }
        let weights = try await db.dbQueue.read { try WeightEntry.fetchAll($0) }
        let state = try await db.dbQueue.read { try HealthLogsSyncState.fetchOne($0) }

        XCTAssertEqual(walks.count, 1)
        XCTAssertEqual(walks[0].miles, 2.5, accuracy: 0.001)
        XCTAssertEqual(weights.count, 1)
        XCTAssertEqual(weights[0].weightLbs, 165.5, accuracy: 0.001)
        XCTAssertEqual(state?.cursorWalks, 5)
        XCTAssertEqual(state?.cursorWeights, 7)
    }

    func test_syncRepo_pendingQueueClears() async throws {
        let json = """
        {"cursor_walks":1,"cursor_weights":1,"walks":[],"weights":[]}
        """
        StubURLProtocol.response = (200, Data(json.utf8))
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [StubURLProtocol.self]
        let db = try AppDatabase.inMemory(migrations: [HealthSchema.migration])
        let api = ApiClient(tokens: InMemoryTokenStore(), session: URLSession(configuration: config))
        let repo = HealthLogsSyncRepository(db: db, api: api)

        try repo.enqueueWalk("w1")
        try repo.enqueueWeight("wt1")

        let before = try await db.dbQueue.read {
            (try WalkPendingMutation.fetchCount($0), try WeightPendingMutation.fetchCount($0))
        }
        XCTAssertEqual(before.0, 1)
        XCTAssertEqual(before.1, 1)

        _ = try await repo.sync()

        let after = try await db.dbQueue.read {
            (try WalkPendingMutation.fetchCount($0), try WeightPendingMutation.fetchCount($0))
        }
        XCTAssertEqual(after.0, 0)
        XCTAssertEqual(after.1, 0)
    }

    func test_schema_createsTables() throws {
        let db = try AppDatabase.inMemory(migrations: [HealthSchema.migration])
        try db.dbQueue.read { dbc in
            XCTAssertTrue(try dbc.tableExists("weight_entries"))
            XCTAssertTrue(try dbc.tableExists("walk_entries"))
            XCTAssertTrue(try dbc.tableExists("walk_pending_mutations"))
            XCTAssertTrue(try dbc.tableExists("weight_pending_mutations"))
            XCTAssertTrue(try dbc.tableExists("health_logs_sync_state"))
        }
    }
}
