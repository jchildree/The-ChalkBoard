import XCTest
@testable import Chalkboard

private final class StubSyncable: Syncable, @unchecked Sendable {
    let name: String
    let shouldThrow: Bool
    private(set) var called = false

    init(name: String, shouldThrow: Bool = false) {
        self.name = name
        self.shouldThrow = shouldThrow
    }

    struct Boom: Error {}

    func sync() async throws -> Int {
        called = true
        if shouldThrow { throw Boom() }
        return 0
    }
}

@MainActor
final class SyncSchedulerTests: XCTestCase {

    func testSyncAllCallsEach() async {
        let a = StubSyncable(name: "a")
        let b = StubSyncable(name: "b")
        let scheduler = SyncScheduler([a, b])
        await scheduler.syncAll()
        XCTAssertTrue(a.called)
        XCTAssertTrue(b.called)
        XCTAssertNil(scheduler.lastError)
    }

    func testOneThrowingDoesNotAbortRest() async {
        let a = StubSyncable(name: "a", shouldThrow: true)
        let b = StubSyncable(name: "b")
        let scheduler = SyncScheduler([a, b])
        await scheduler.syncAll()
        XCTAssertTrue(a.called)
        XCTAssertTrue(b.called)
        XCTAssertNotNil(scheduler.lastError)
        XCTAssertTrue(scheduler.lastError?.hasPrefix("a:") == true)
    }
}
