import SwiftUI

/// Shared design tokens. Source: docs/UX-UI/project/Main.dc.html.
enum Tokens {
    enum Colors {
        static let accent = Color(hex: 0x0A6CE0)
        static let label = Color(hex: 0x111114)
        static let secondary = Color(hex: 0x5C5C61)
        static let background = Color(hex: 0xF2F2F7)
        static let card = Color.white
        static let separator = Color(hex: 0xD9D9DE)

        // Bright fills: rings, bars and dots only.
        static let onTrack = Color(hex: 0x34C759)
        static let attention = Color(hex: 0xFF9F0A)
        static let safety = Color(hex: 0xFF453A)

        // Status text pairs (contrast at least 4.5:1).
        static let onTrackText = Color(hex: 0x17692F)
        static let onTrackFill = Color(hex: 0xE3F4E8)
        static let attentionText = Color(hex: 0x9A4A00)
        static let attentionFill = Color(hex: 0xFFF1DB)
        static let safetyText = Color(hex: 0xB3261E)
        static let safetyFill = Color(hex: 0xFDE4E2)
        static let infoText = Color(hex: 0x0859BB)
        static let infoFill = Color(hex: 0xE6F0FC)

        static let protein = Color(hex: 0x0A6CE0)
        static let carbs = Color(hex: 0xE8A200)
        static let fat = Color(hex: 0x1BA39C)
    }

    enum Radius {
        static let card: CGFloat = 16
        static let row: CGFloat = 12
    }

    /// The design scale (size at the default text size). Every style grows and shrinks with the person's
    /// Dynamic Type setting, so text stays readable for everyone.
    enum Typography {
        struct Spec: Equatable {
            let size: CGFloat
            let weight: UIFont.Weight
            let style: UIFont.TextStyle
        }

        static let largeTitleSpec = Spec(size: 34, weight: .bold, style: .largeTitle)
        static let titleSpec = Spec(size: 22, weight: .semibold, style: .title2)
        static let headlineSpec = Spec(size: 17, weight: .semibold, style: .headline)
        static let bodySpec = Spec(size: 17, weight: .regular, style: .body)
        static let subheadSpec = Spec(size: 15, weight: .regular, style: .subheadline)
        static let footnoteSpec = Spec(size: 13, weight: .regular, style: .footnote)

        static func scaled(_ spec: Spec) -> Font {
            let base = UIFont.systemFont(ofSize: spec.size, weight: spec.weight)
            return Font(UIFontMetrics(forTextStyle: spec.style).scaledFont(for: base))
        }

        static var largeTitle: Font { scaled(largeTitleSpec) }
        static var title: Font { scaled(titleSpec) }
        static var headline: Font { scaled(headlineSpec) }
        static var body: Font { scaled(bodySpec) }
        static var subhead: Font { scaled(subheadSpec) }
        static var footnote: Font { scaled(footnoteSpec) }
    }
}

extension Color {
    init(hex: UInt32) {
        self.init(
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255
        )
    }
}
