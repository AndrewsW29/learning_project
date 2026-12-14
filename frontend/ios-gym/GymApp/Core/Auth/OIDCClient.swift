import AuthenticationServices
import Foundation

struct OIDCConfig {
    let issuer: URL
    let clientId: String
    let redirectURI: String

    /// Local development: the Keycloak realm from backend/docker-compose.yml.
    static let development = OIDCConfig(
        issuer: URL(string: "http://localhost:8180/realms/gym")!,
        clientId: "gym-app",
        redirectURI: "com.gym.app://auth/callback")
}

enum OIDCError: Error, Equatable {
    case cancelled
    case stateMismatch
    case missingCode
    case tokenRequestFailed
}

/// Opens the system sign-in page and returns the redirect URL. Separate so tests can fake it.
protocol WebAuthLauncher {
    func authenticate(url: URL, callbackScheme: String) async throws -> URL
}

/// Authorization code flow with PKCE against the identity provider.
final class OIDCClient {
    private let config: OIDCConfig
    private let transport: HTTPTransport
    private let launcher: WebAuthLauncher

    init(config: OIDCConfig, transport: HTTPTransport = URLSession.shared, launcher: WebAuthLauncher) {
        self.config = config
        self.transport = transport
        self.launcher = launcher
    }

    func authorizationURL(challenge: String, state: String) -> URL {
        var components = URLComponents(url: config.issuer.appendingPathComponent("protocol/openid-connect/auth"),
                                       resolvingAgainstBaseURL: false)!
        components.queryItems = [
            URLQueryItem(name: "response_type", value: "code"),
            URLQueryItem(name: "client_id", value: config.clientId),
            URLQueryItem(name: "redirect_uri", value: config.redirectURI),
            URLQueryItem(name: "scope", value: "openid profile email"),
            URLQueryItem(name: "code_challenge", value: challenge),
            URLQueryItem(name: "code_challenge_method", value: "S256"),
            URLQueryItem(name: "state", value: state),
        ]
        return components.url!
    }

    func signIn(into store: TokenStore) async throws {
        let verifier = PKCE.makeVerifier()
        let state = UUID().uuidString
        let url = authorizationURL(challenge: PKCE.challenge(forVerifier: verifier), state: state)
        let scheme = URL(string: config.redirectURI)?.scheme ?? ""

        let callback = try await launcher.authenticate(url: url, callbackScheme: scheme)
        let items = URLComponents(url: callback, resolvingAgainstBaseURL: false)?.queryItems ?? []
        guard items.first(where: { $0.name == "state" })?.value == state else { throw OIDCError.stateMismatch }
        guard let code = items.first(where: { $0.name == "code" })?.value else { throw OIDCError.missingCode }

        store.save(try await exchange(code: code, verifier: verifier))
    }

    private func exchange(code: String, verifier: String) async throws -> String {
        var request = URLRequest(url: config.issuer.appendingPathComponent("protocol/openid-connect/token"))
        request.httpMethod = "POST"
        request.setValue("application/x-www-form-urlencoded", forHTTPHeaderField: "Content-Type")
        let form = ["grant_type": "authorization_code", "code": code, "client_id": config.clientId,
                    "redirect_uri": config.redirectURI, "code_verifier": verifier]
        let pairs = form.map { "\($0.key)=\(Self.formEncode($0.value))" }.sorted()
        request.httpBody = Data(pairs.joined(separator: "&").utf8)

        let (data, response) = try await transport.data(for: request)
        guard response.statusCode == 200,
              let reply = try? JSONDecoder().decode(TokenReply.self, from: data) else {
            throw OIDCError.tokenRequestFailed
        }
        return reply.accessToken
    }

    private static let unreserved = CharacterSet(
        charactersIn: "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-._~")

    private static func formEncode(_ value: String) -> String {
        value.addingPercentEncoding(withAllowedCharacters: unreserved) ?? value
    }
}

private struct TokenReply: Decodable {
    let accessToken: String
    enum CodingKeys: String, CodingKey { case accessToken = "access_token" }
}

/// The real launcher: the system sign-in sheet.
final class SystemWebAuthLauncher: NSObject, WebAuthLauncher, ASWebAuthenticationPresentationContextProviding {
    func authenticate(url: URL, callbackScheme: String) async throws -> URL {
        try await withCheckedThrowingContinuation { continuation in
            let session = ASWebAuthenticationSession(url: url, callbackURLScheme: callbackScheme) { callback, error in
                if let callback {
                    continuation.resume(returning: callback)
                } else {
                    continuation.resume(throwing: error ?? OIDCError.cancelled)
                }
            }
            session.presentationContextProvider = self
            session.start()
        }
    }

    func presentationAnchor(for session: ASWebAuthenticationSession) -> ASPresentationAnchor {
        ASPresentationAnchor()
    }
}
