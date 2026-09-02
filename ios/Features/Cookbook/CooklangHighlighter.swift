import SwiftUI

struct CooklangHighlighter {

    static func highlight(_ text: String) -> AttributedString {
        var result = AttributedString(text)

        applyPattern(ingredientPattern, color: Chalk.purple, to: &result, in: text)
        applyPattern(cookwarePattern, color: Chalk.warn, to: &result, in: text)
        applyPattern(timerPattern, color: timerColor, to: &result, in: text)
        applyMetadata(to: &result, in: text)

        return result
    }

    private static let timerColor = Color(hex: 0x2A8B8B)

    private static let ingredientPattern = try! NSRegularExpression(
        pattern: #"@\w[\w\s]*(\{[^}]*\})?"#
    )
    private static let cookwarePattern = try! NSRegularExpression(
        pattern: #"#\w[\w\s]*(\{[^}]*\})?"#
    )
    private static let timerPattern = try! NSRegularExpression(
        pattern: #"~\{[^}]*\}"#
    )
    private static let metadataPattern = try! NSRegularExpression(
        pattern: #"^>>\s*.+:.+$"#,
        options: .anchorsMatchLines
    )

    private static func applyPattern(
        _ regex: NSRegularExpression,
        color: Color,
        to attributed: inout AttributedString,
        in raw: String
    ) {
        let nsRange = NSRange(raw.startIndex..., in: raw)
        for match in regex.matches(in: raw, range: nsRange) {
            guard let range = Range(match.range, in: raw) else { continue }
            if let attrRange = attributedRange(for: range, in: raw, attributed: attributed) {
                attributed[attrRange].foregroundColor = color
            }
        }
    }

    private static func applyMetadata(to attributed: inout AttributedString, in raw: String) {
        let nsRange = NSRange(raw.startIndex..., in: raw)
        for match in metadataPattern.matches(in: raw, range: nsRange) {
            guard let range = Range(match.range, in: raw) else { continue }
            if let attrRange = attributedRange(for: range, in: raw, attributed: attributed) {
                attributed[attrRange].foregroundColor = Chalk.purpleText
                attributed[attrRange].obliqueness = 0.2
            }
        }
    }

    private static func attributedRange(
        for range: Range<String.Index>,
        in raw: String,
        attributed: AttributedString
    ) -> Range<AttributedString.Index>? {
        let lower = AttributedString.Index(range.lowerBound, within: attributed)
        let upper = AttributedString.Index(range.upperBound, within: attributed)
        guard let l = lower, let u = upper else { return nil }
        return l..<u
    }
}
