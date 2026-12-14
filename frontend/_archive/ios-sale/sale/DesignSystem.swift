import SwiftUI

extension Color {
    init(hex: String) {
        let hex = hex.trimmingCharacters(in: CharacterSet.alphanumerics.inverted)
        var int: UInt64 = 0
        Scanner(string: hex).scanHexInt64(&int)
        let a, r, g, b: UInt64
        switch hex.count {
        case 3:  (a, r, g, b) = (255, (int >> 8) * 17, (int >> 4 & 0xF) * 17, (int & 0xF) * 17)
        case 6:  (a, r, g, b) = (255, int >> 16, int >> 8 & 0xFF, int & 0xFF)
        case 8:  (a, r, g, b) = (int >> 24, int >> 16 & 0xFF, int >> 8 & 0xFF, int & 0xFF)
        default: (a, r, g, b) = (255, 0, 0, 0)
        }
        self.init(.sRGB,
                  red:     Double(r) / 255,
                  green:   Double(g) / 255,
                  blue:    Double(b) / 255,
                  opacity: Double(a) / 255)
    }

    // Brand
    static let brandRed      = Color(hex: "E11A2B")
    static let brandRed700   = Color(hex: "C2161F")
    static let brandRed050   = Color(hex: "FDEFF1")
    static let brandYellow   = Color(hex: "FFCB05")

    // Surface
    static let surfaceTint   = Color(hex: "F5F4F2")
    static let surfaceSunken = Color(hex: "EFEDE8")

    // Foreground
    static let fg1           = Color(hex: "1A1A1A")
    static let fg2           = Color(hex: "5C5C66")
    static let fg3           = Color(hex: "9A98A0")

    // Borders & semantic
    static let borderColor   = Color(hex: "E6E4E0")
    static let successGreen  = Color(hex: "1FAE6B")
    static let infoBlue      = Color(hex: "2A6FDB")
}
