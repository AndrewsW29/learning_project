import XCTest
@testable import GymApp

private func token(_ claims: [String: Any]) -> String {
    func encode(_ object: [String: Any]) -> String {
        let data = try! JSONSerialization.data(withJSONObject: object)
        return data.base64EncodedString()
            .replacingOccurrences(of: "+", with: "-").replacingOccurrences(of: "/", with: "_")
            .replacingOccurrences(of: "=", with: "")
    }
    return "\(encode(["alg": "RS256"])).\(encode(claims)).signature"
}

final class AccessTokenTests: XCTestCase {
    func testReadsRolesGymIdsAndExpiry() throws {
        let exp = Date().addingTimeInterval(3600).timeIntervalSince1970
        let parsed = try XCTUnwrap(AccessToken(raw: token(["exp": exp, "realm_access": ["roles": ["client"]], "gym_ids": ["gym-a"]])))

        XCTAssertEqual(parsed.roles, ["client"])
        XCTAssertEqual(parsed.gymIds, ["gym-a"])
        XCTAssertFalse(parsed.isExpired(now: Date()))
    }

    func testAnExpiredTokenIsExpired() throws {
        let exp = Date().addingTimeInterval(-10).timeIntervalSince1970
        let parsed = try XCTUnwrap(AccessToken(raw: token(["exp": exp])))

        XCTAssertTrue(parsed.isExpired(now: Date()))
    }

    func testAGarbledTokenIsRejected() {
        XCTAssertNil(AccessToken(raw: "not.a.jwt"))
        XCTAssertNil(AccessToken(raw: "onlyonepart"))
    }
}

final class PKCETests: XCTestCase {
    func testMatchesTheRFC7636Example() {
        // RFC 7636, Appendix B.
        let challenge = PKCE.challenge(forVerifier: "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk")

        XCTAssertEqual(challenge, "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM")
    }

    func testVerifiersAreLongRandomAndUrlSafe() {
        let first = PKCE.makeVerifier()
        let second = PKCE.makeVerifier()

        XCTAssertGreaterThanOrEqual(first.count, 43)
        XCTAssertNotEqual(first, second)
        XCTAssertNil(first.rangeOfCharacter(from: CharacterSet(charactersIn: "+/=")))
    }
}

final class AuthSessionTests: XCTestCase {
    private func session(storing raw: String? = nil) -> AuthSession {
        let store = InMemoryTokenStore()
        if let raw { store.save(raw) }
        return AuthSession(store: store)
    }

    func testIsSignedOutWithoutAToken() {
        let auth = session()
        XCTAssertFalse(auth.isSignedIn)
        XCTAssertNil(auth.accessToken)
    }

    func testIsSignedInWithAValidToken() {
        let exp = Date().addingTimeInterval(3600).timeIntervalSince1970
        let auth = session(storing: token(["exp": exp, "realm_access": ["roles": ["client"]]]))

        XCTAssertTrue(auth.isSignedIn)
        XCTAssertEqual(auth.roles, ["client"])
        XCTAssertNotNil(auth.accessToken)
    }

    func testAnExpiredTokenMeansSignedOut() {
        let exp = Date().addingTimeInterval(-5).timeIntervalSince1970

        XCTAssertFalse(session(storing: token(["exp": exp])).isSignedIn)
    }

    func testTheActiveGymIsTheFirstOfThePerson() {
        let exp = Date().addingTimeInterval(3600).timeIntervalSince1970
        let withGym = session(storing: token(["exp": exp, "gym_ids": ["gym-a", "gym-b"]]))
        let without = session(storing: token(["exp": exp]))

        XCTAssertEqual(withGym.activeGymId, "gym-a")
        XCTAssertNil(without.activeGymId)
    }

    func testSignOutClearsTheStoredToken() {
        let exp = Date().addingTimeInterval(3600).timeIntervalSince1970
        let auth = session(storing: token(["exp": exp]))

        auth.signOut()

        XCTAssertFalse(auth.isSignedIn)
    }
}

final class KeychainTokenStoreTests: XCTestCase {
    func testRoundTripsAndDeletes() {
        let store = KeychainTokenStore(service: "com.gym.app.tests.\(UUID().uuidString)")

        XCTAssertNil(store.load())
        store.save("secret-token")
        XCTAssertEqual(store.load(), "secret-token")
        store.clear()
        XCTAssertNil(store.load())
    }
}

final class OIDCClientTests: XCTestCase {
    private struct FakeLauncher: WebAuthLauncher {
        var callback: (URL) -> URL
        func authenticate(url: URL, callbackScheme: String) async throws -> URL { callback(url) }
    }

    private let config = OIDCConfig(issuer: URL(string: "http://localhost:8180/realms/gym")!, clientId: "gym-app",
                                    redirectURI: "com.gym.app://auth/callback")

    func testBuildsAnAuthorizationUrlWithPKCEAndState() throws {
        let url = OIDCClient(config: config, transport: StubTransport([]), launcher: FakeLauncher(callback: { $0 }))
            .authorizationURL(challenge: "CHALLENGE", state: "STATE")
        let items = Dictionary(uniqueKeysWithValues: URLComponents(url: url, resolvingAgainstBaseURL: false)!.queryItems!.map { ($0.name, $0.value ?? "") })

        XCTAssertEqual(url.path, "/realms/gym/protocol/openid-connect/auth")
        XCTAssertEqual(items["response_type"], "code")
        XCTAssertEqual(items["code_challenge_method"], "S256")
        XCTAssertEqual(items["code_challenge"], "CHALLENGE")
        XCTAssertEqual(items["state"], "STATE")
        XCTAssertEqual(items["client_id"], "gym-app")
    }

    func testSignInExchangesTheCodeForATokenAndStoresIt() async throws {
        let exp = Date().addingTimeInterval(3600).timeIntervalSince1970
        let access = token(["exp": exp, "realm_access": ["roles": ["client"]]])
        let transport = StubTransport([.ok(#"{"access_token":"\#(access)","refresh_token":"r"}"#)])
        let launcher = FakeLauncher { url in
            let state = URLComponents(url: url, resolvingAgainstBaseURL: false)!.queryItems!.first { $0.name == "state" }!.value!
            return URL(string: "com.gym.app://auth/callback?code=CODE123&state=\(state)")!
        }
        let store = InMemoryTokenStore()

        try await OIDCClient(config: config, transport: transport, launcher: launcher).signIn(into: store)

        XCTAssertEqual(store.load(), access)
        let body = String(data: transport.requests[0].httpBody ?? Data(), encoding: .utf8) ?? ""
        XCTAssertTrue(body.contains("grant_type=authorization_code"))
        XCTAssertTrue(body.contains("code=CODE123"))
        XCTAssertTrue(body.contains("code_verifier="))
        XCTAssertEqual(transport.requests[0].url?.path, "/realms/gym/protocol/openid-connect/token")
    }

    func testRefusesAReplyWithTheWrongState() async {
        let launcher = FakeLauncher { _ in URL(string: "com.gym.app://auth/callback?code=C&state=WRONG")! }

        do {
            try await OIDCClient(config: config, transport: StubTransport([]), launcher: launcher).signIn(into: InMemoryTokenStore())
            XCTFail("expected a failure")
        } catch {
            XCTAssertEqual(error as? OIDCError, .stateMismatch)
        }
    }
}
