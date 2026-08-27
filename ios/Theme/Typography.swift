import SwiftUI

enum ChalkFont {
    // Nunito is shipped as a variable ttf; ExtraBold/Black map onto the Bold face.
    static func nunito(_ size: CGFloat, weight: Font.Weight = .regular) -> Font {
        let name: String
        switch weight {
        case .bold, .heavy, .black: name = "Nunito-Bold"
        case .semibold: name = "Nunito-SemiBold"
        default: name = "Nunito-Regular"
        }
        return .custom(name, size: size)
    }

    static func caveat(_ size: CGFloat) -> Font {
        .custom("Caveat-Bold", size: size)
    }
}

// Type scale mirrors android ui/theme/Type.kt (size / android line-height / tracking).
// SwiftUI Font carries size + weight only; line-height/tracking are view-level and
// applied by components where they matter.
enum ChalkText {
    static let headlineMedium = ChalkFont.nunito(24, weight: .heavy)   // 24/28 -0.4
    static let titleLarge = ChalkFont.nunito(21, weight: .heavy)       // 21/26 -0.3
    static let titleMedium = ChalkFont.nunito(17, weight: .heavy)      // 17/22 -0.2
    static let labelLarge = ChalkFont.nunito(17, weight: .heavy)       // 17/20
    static let bodyLarge = ChalkFont.nunito(15, weight: .heavy)        // 15/22
    static let bodyMedium = ChalkFont.nunito(14, weight: .heavy)       // 14/20
    static let bodySmall = ChalkFont.nunito(13, weight: .heavy)        // 13/18
    static let labelSmall = ChalkFont.nunito(12, weight: .heavy)       // 12/16
    static let display = ChalkFont.caveat(44)                          // Caveat 44/48
    static let navLabel = ChalkFont.nunito(12, weight: .semibold)

    // Back-compat aliases used by the existing auth scaffold.
    static let headline = headlineMedium
    static let title = titleMedium
    static let body = bodyLarge
    static let label = labelLarge
}
