import SwiftUI

/// Placeholder until the Today story is built (see specs/001-gym-instructor-platform/tasks.md).
struct TodayView: View {
    @EnvironmentObject private var environment: AppEnvironment
    @State private var showingProfile = false

    var body: some View {
        NavigationStack {
            Text("Today")
                .font(Tokens.Typography.body)
                .foregroundStyle(Tokens.Colors.secondary)
                .navigationTitle("Today")
                .toolbar {
                    NotificationsBell(viewModel: environment.notifications)
                    Button { showingProfile = true } label: {
                        Image(systemName: "person.crop.circle").frame(minWidth: 44, minHeight: 44)
                    }
                    .accessibilityLabel("Profile and settings")
                }
                .sheet(isPresented: $showingProfile) { ProfileView(viewModel: environment.profile) }
        }
    }
}
