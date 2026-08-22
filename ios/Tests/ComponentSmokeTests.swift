import XCTest
import SwiftUI
@testable import Chalkboard

final class ComponentSmokeTests: XCTestCase {

    private func host<V: View>(_ view: V) {
        let controller = UIHostingController(rootView: view)
        controller.loadViewIfNeeded()
        XCTAssertNotNil(controller.view)
    }

    func testChalkButtons() {
        host(ChalkButton("Go") {})
        host(ChalkButton("Loading", loading: true) {})
        host(ChalkSecondaryButton("Back") {})
    }

    func testChalkTextField() {
        host(ChalkTextField("Email", text: .constant("")))
        host(ChalkTextField("Password", text: .constant(""), secure: true))
    }

    func testChalkCardAndBadge() {
        host(ChalkCard { Text("x") })
        host(ChalkBadge("New"))
    }

    func testScreenScaffold() {
        host(ScreenScaffold(title: "Cookbook") { Text("body") })
        host(ScreenScaffold(scrollable: true) { Text("body") })
    }

    func testAppShell() {
        let destinations = AppShellDestinations(
            home: { AnyView(Text("home")) },
            inbox: { AnyView(Text("inbox")) },
            cookbook: { AnyView(Text("cookbook")) },
            calendar: { AnyView(Text("calendar")) },
            health: { AnyView(Text("health")) }
        )
        host(AppShell(destinations: destinations))
    }
}
