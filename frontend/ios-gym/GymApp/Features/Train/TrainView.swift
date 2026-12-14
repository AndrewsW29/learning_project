import SwiftUI

/// Placeholder until the Train story is built (see specs/001-gym-instructor-platform/tasks.md).
struct TrainView: View {
    var body: some View {
        NavigationStack {
            Text("Train")
                .font(Tokens.Typography.body)
                .foregroundStyle(Tokens.Colors.secondary)
                .navigationTitle("Train")
        }
    }
}
