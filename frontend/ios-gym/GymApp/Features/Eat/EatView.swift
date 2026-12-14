import SwiftUI

/// Placeholder until the Eat story is built (see specs/001-gym-instructor-platform/tasks.md).
struct EatView: View {
    var body: some View {
        NavigationStack {
            Text("Eat")
                .font(Tokens.Typography.body)
                .foregroundStyle(Tokens.Colors.secondary)
                .navigationTitle("Eat")
        }
    }
}
