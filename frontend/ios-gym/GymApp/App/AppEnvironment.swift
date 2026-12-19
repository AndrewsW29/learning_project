import Foundation

/// Builds the long-lived objects once and hands them to the screens.
@MainActor
final class AppEnvironment: ObservableObject {
    let session: AuthSession
    let api: APIClient
    let syncQueue: SyncQueue
    let notifications: NotificationsViewModel
    let profile: ProfileViewModel
    let devices: DeviceRegistrar
    private let tokenStore: TokenStore
    private let oidc: OIDCClient

    init(config: OIDCConfig = .development, apiBaseURL: URL = URL(string: "http://localhost:8080/v1")!) {
        let store = KeychainTokenStore()
        let session = AuthSession(store: store)
        let client = APIClient(baseURL: apiBaseURL, tokenProvider: { session.accessToken },
                               onUnauthorized: { session.signOut() })
        tokenStore = store
        self.session = session
        api = client
        oidc = OIDCClient(config: config, launcher: SystemWebAuthLauncher())
        notifications = NotificationsViewModel(api: client, gymId: { session.activeGymId })
        profile = ProfileViewModel(api: client)
        devices = DeviceRegistrar(api: client)
        syncQueue = SyncQueue(store: FileOutboxStore(url: Self.outboxURL)) { request in
            let apiRequest = APIRequest(method: request.method, path: request.path, body: request.body)
            _ = try await client.sendData(apiRequest)
        }
    }

    func signIn() async throws {
        try await oidc.signIn(into: tokenStore)
        await MainActor.run { session.objectWillChange.send() }
    }

    private static var outboxURL: URL {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        try? FileManager.default.createDirectory(at: base, withIntermediateDirectories: true)
        return base.appendingPathComponent("outbox.json")
    }
}
