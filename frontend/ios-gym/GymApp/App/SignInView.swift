import SwiftUI

struct SignInView: View {
    @EnvironmentObject private var environment: AppEnvironment
    @State private var message: String?

    var body: some View {
        VStack(spacing: 16) {
            Text("Gym").font(Tokens.Typography.largeTitle)
            Text("Sign in to see your plan.").font(Tokens.Typography.body).foregroundStyle(Tokens.Colors.secondary)
            Button("Sign in") {
                Task {
                    do { try await environment.signIn() } catch { message = "We could not sign you in. Try again." }
                }
            }
            .buttonStyle(.borderedProminent)
            .frame(minHeight: 44)
            if let message { Text(message).font(Tokens.Typography.footnote).foregroundStyle(Tokens.Colors.safetyText) }
        }
        .padding(24)
    }
}
