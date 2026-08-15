import SwiftUI

enum ChalkFont {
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

enum ChalkText {
    static let headline = ChalkFont.nunito(24, weight: .bold)
    static let title = ChalkFont.nunito(18, weight: .semibold)
    static let body = ChalkFont.nunito(15)
    static let label = ChalkFont.nunito(13, weight: .semibold)
    static let display = ChalkFont.caveat(30)
}
