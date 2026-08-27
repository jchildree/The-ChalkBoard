import XCTest
import SwiftUI
@testable import Chalkboard

final class CooklangHighlighterTests: XCTestCase {

    func testIngredientSpanApplied() {
        let result = CooklangHighlighter.highlight("@pasta{80%g} boil it")
        let runs = Array(result.runs)
        let ingredientRun = runs.first { $0.foregroundColor == Chalk.purple }
        XCTAssertNotNil(ingredientRun)
    }

    func testCookwareSpanApplied() {
        let result = CooklangHighlighter.highlight("use #frying pan{} on heat")
        let runs = Array(result.runs)
        let cookwareRun = runs.first { $0.foregroundColor == Chalk.warn }
        XCTAssertNotNil(cookwareRun)
    }

    func testTimerSpanApplied() {
        let result = CooklangHighlighter.highlight("wait ~{10 minutes}")
        let runs = Array(result.runs)
        let timerRun = runs.first { $0.foregroundColor == Color(hex: 0x2A8B8B) }
        XCTAssertNotNil(timerRun)
    }

    func testMetadataSpanApplied() {
        let result = CooklangHighlighter.highlight(">> servings: 4")
        let runs = Array(result.runs)
        let metaRun = runs.first { $0.foregroundColor == Chalk.purpleText }
        XCTAssertNotNil(metaRun)
    }

    func testPlainTextHasNoColorSpans() {
        let result = CooklangHighlighter.highlight("boil water for ten minutes")
        let coloredRun = Array(result.runs).first { $0.foregroundColor != nil }
        XCTAssertNil(coloredRun)
    }
}
