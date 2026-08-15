import SwiftUI

extension Color {
    init(hex: UInt32) {
        self.init(
            red: Double((hex >> 16) & 0xFF) / 255.0,
            green: Double((hex >> 8) & 0xFF) / 255.0,
            blue: Double(hex & 0xFF) / 255.0
        )
    }
}

enum Chalk {
    static let purple = Color(hex: 0x6C3FB5)
    static let purpleLight = Color(hex: 0x9A6BD9)
    static let purpleMid = Color(hex: 0x8A5BCB)
    static let purpleWash = Color(hex: 0xF3EBFB)
    static let purpleText = Color(hex: 0x5B3A9B)
    static let ink = Color(hex: 0x3B2E52)
    static let cream = Color(hex: 0xFBEFD2)

    static let border = Color(hex: 0xEBE2F5)
    static let inputBorder = Color(hex: 0xE2D3F3)
    static let inputBg = Color(hex: 0xFAF7FC)
    static let surface = Color(hex: 0xFFFFFF)

    static let success = Color(hex: 0x3E7A4C)
    static let warn = Color(hex: 0xA8853B)
    static let error = Color(hex: 0xB04747)
    static let errorWash = Color(hex: 0xFBE9E9)
}
