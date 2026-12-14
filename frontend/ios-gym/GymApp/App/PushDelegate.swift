import UIKit

/// Receives the phone's push token from the system and hands it to the app.
final class PushDelegate: NSObject, UIApplicationDelegate {
    var onToken: ((Data) -> Void)?

    func application(_ application: UIApplication, didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
        onToken?(deviceToken)
    }

    func application(_ application: UIApplication, didFailToRegisterForRemoteNotificationsWithError error: Error) {
        // Alerts are optional: the in-app list keeps working without them.
    }
}
