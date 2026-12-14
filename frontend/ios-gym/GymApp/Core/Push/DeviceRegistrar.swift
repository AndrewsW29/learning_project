import Foundation

/// Tells the backend which phone to alert. The phone keeps one id for good, so repeating the call is safe.
final class DeviceRegistrar {
    private let api: APIClient
    private let defaults: UserDefaults
    private let idKey = "gym.device-id"

    init(api: APIClient, defaults: UserDefaults = .standard) {
        self.api = api
        self.defaults = defaults
    }

    static func hex(_ token: Data) -> String {
        token.map { String(format: "%02x", $0) }.joined()
    }

    private var deviceId: String {
        if let existing = defaults.string(forKey: idKey) { return existing }
        let created = UUID().uuidString.lowercased()
        defaults.set(created, forKey: idKey)
        return created
    }

    func register(token: Data) async throws {
        let body = try JSONSerialization.data(withJSONObject: ["platform": "ios", "token": Self.hex(token)])
        try await api.sendData(.put("/device-tokens/\(deviceId)", body: body))
    }
}
