import SwiftUI

/// Placeholder until the Progress story is built (see specs/001-gym-instructor-platform/tasks.md).
struct ProgressTabView: View {
    var body: some View {
        NavigationStack {
            Text("Progress")
                .font(Tokens.Typography.body)
                .foregroundStyle(Tokens.Colors.secondary)
                .navigationTitle("Progress")
        }
    }
}
