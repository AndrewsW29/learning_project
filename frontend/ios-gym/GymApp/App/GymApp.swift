import SwiftUI
import UserNotifications

@main
struct GymApp: App {
    @UIApplicationDelegateAdaptor(PushDelegate.self) private var pushDelegate
    @StateObject private var environment = AppEnvironment()

    var body: some Scene {
        WindowGroup {
            SessionGate(session: environment.session)
                .environmentObject(environment)
                .task { await PushSetup.start(environment: environment, delegate: pushDelegate) }
        }
    }
}

/// Shows the app when signed in, the sign-in page otherwise; a 401 flips it back by itself.
private struct SessionGate: View {
    @ObservedObject var session: AuthSession

    var body: some View {
        if session.isSignedIn { RootView() } else { SignInView() }
    }
}

/// Asks permission for alerts after sign-in and registers the phone when the system gives a token.
enum PushSetup {
    @MainActor
    static func start(environment: AppEnvironment, delegate: PushDelegate) async {
        delegate.onToken = { token in
            Task { try? await environment.devices.register(token: token) }
        }
        guard environment.session.isSignedIn else { return }
        let center = UNUserNotificationCenter.current()
        let granted = try? await center.requestAuthorization(options: [.alert, .badge, .sound])
        if granted == true { UIApplication.shared.registerForRemoteNotifications() }
    }
}
