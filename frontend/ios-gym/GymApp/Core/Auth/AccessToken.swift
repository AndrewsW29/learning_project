import Foundation

/// What the app needs from the access token: who may do what, and until when.
struct AccessToken: Equatable {
    let raw: String
    let roles: [String]
    let gymIds: [String]
    private let expiry: Date?

    init?(raw: String) {
        let parts = raw.split(separator: ".")
        guard parts.count == 3, let payload = Data(base64URL: String(parts[1])),
              let json = try? JSONSerialization.jsonObject(with: payload) as? [String: Any] else { return nil }
        self.raw = raw
        roles = (json["realm_access"] as? [String: Any])?["roles"] as? [String] ?? []
        gymIds = json["gym_ids"] as? [String] ?? []
        expiry = (json["exp"] as? TimeInterval).map(Date.init(timeIntervalSince1970:))
    }

    func isExpired(now: Date) -> Bool {
        guard let expiry else { return true }
        return expiry <= now
    }
}

extension Data {
    init?(base64URL: String) {
        var text = base64URL.replacingOccurrences(of: "-", with: "+").replacingOccurrences(of: "_", with: "/")
        while text.count % 4 != 0 { text.append("=") }
        self.init(base64Encoded: text)
    }

    var base64URLEncoded: String {
        base64EncodedString().replacingOccurrences(of: "+", with: "-").replacingOccurrences(of: "/", with: "_")
            .replacingOccurrences(of: "=", with: "")
    }
}
