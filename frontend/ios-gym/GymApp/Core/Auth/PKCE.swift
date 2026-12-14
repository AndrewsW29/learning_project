import CryptoKit
import Foundation

/// Proof Key for Code Exchange (RFC 7636), so a stolen redirect cannot be turned into a token.
enum PKCE {
    private static let verifierBytes = 32

    static func makeVerifier() -> String {
        var bytes = [UInt8](repeating: 0, count: verifierBytes)
        _ = SecRandomCopyBytes(kSecRandomDefault, bytes.count, &bytes)
        return Data(bytes).base64URLEncoded
    }

    static func challenge(forVerifier verifier: String) -> String {
        Data(SHA256.hash(data: Data(verifier.utf8))).base64URLEncoded
    }
}
