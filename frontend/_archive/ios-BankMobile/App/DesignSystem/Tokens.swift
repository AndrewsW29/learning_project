import SwiftUI

// SYNC-WITH-002: placeholder tokens until config/ux-ui/design-system.md exists (feature 002 T005).
// Replace values from that file, keep these names.
enum Tokens {
    enum Spacing {
        static let xs: CGFloat = 4
        static let sm: CGFloat = 8
        static let md: CGFloat = 16
        static let lg: CGFloat = 24
        static let xl: CGFloat = 32
    }

    enum Radius {
        static let control: CGFloat = 10
        static let card: CGFloat = 16
    }

    enum Palette {
        static let accent = Color("AccentColor")
        static let surface = Color(.secondarySystemGroupedBackground)
        static let background = Color(.systemGroupedBackground)
        static let success = Color.green
        static let danger = Color.red
    }

    /// Minimum touch target (HIG).
    static let minTarget: CGFloat = 44
}
