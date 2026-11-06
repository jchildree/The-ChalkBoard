import XCTest
@testable import Chalkboard

final class RecipeMergeTests: XCTestCase {

    private func recipe(_ id: String, ts: Int64, title: String = "") -> RecipeDto {
        RecipeDto(id: id, title: title, updatedTs: ts)
    }

    func testServerWinsWhenStrictlyNewer() {
        let local = recipe("r", ts: 100, title: "local")
        let server = recipe("r", ts: 101, title: "server")
        XCTAssertEqual(RecipeMerge.winner(local: local, server: server).title, "server")
    }

    func testLocalWinsOnTie() {
        let local = recipe("r", ts: 100, title: "local")
        let server = recipe("r", ts: 100, title: "server")
        XCTAssertEqual(RecipeMerge.winner(local: local, server: server).title, "local")
    }

    func testRowVersionTakesTheHigherSideWhicheverContentWins() {
        var local = recipe("r", ts: 100, title: "local")
        var server = recipe("r", ts: 100, title: "server")
        server.rowVersion = 7
        let acknowledged = RecipeMerge.winner(local: local, server: server)
        XCTAssertEqual(acknowledged.title, "local")
        XCTAssertEqual(acknowledged.rowVersion, 7)

        local.rowVersion = 9
        server.updatedTs = 101
        let serverNewer = RecipeMerge.winner(local: local, server: server)
        XCTAssertEqual(serverNewer.title, "server")
        XCTAssertEqual(serverNewer.rowVersion, 9)
    }

    func testLocalWinsWhenNewer() {
        let local = recipe("r", ts: 200, title: "local")
        let server = recipe("r", ts: 100, title: "server")
        XCTAssertEqual(RecipeMerge.winner(local: local, server: server).title, "local")
    }

    func testServerWinsWhenNoLocal() {
        let server = recipe("r", ts: 1, title: "server")
        XCTAssertEqual(RecipeMerge.winner(local: nil, server: server).title, "server")
    }

    func testCaughtUpWhenServerTsAtLeastLocal() {
        let local = recipe("r", ts: 100)
        XCTAssertTrue(RecipeMerge.serverHasCaughtUp(local: local, server: recipe("r", ts: 100)))
        XCTAssertTrue(RecipeMerge.serverHasCaughtUp(local: local, server: recipe("r", ts: 101)))
        XCTAssertFalse(RecipeMerge.serverHasCaughtUp(local: local, server: recipe("r", ts: 99)))
        XCTAssertFalse(RecipeMerge.serverHasCaughtUp(local: local, server: nil))
    }
}
