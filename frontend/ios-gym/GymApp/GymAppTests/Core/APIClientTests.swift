import XCTest
@testable import GymApp

final class APIClientTests: XCTestCase {
    private struct Me: Decodable, Equatable { let fullName: String }

    private func client(_ transport: StubTransport, token: String? = "abc",
                        slept: @escaping (TimeInterval) -> Void = { _ in },
                        onUnauthorized: @escaping () -> Void = {}) -> APIClient {
        APIClient(baseURL: URL(string: "https://api.test/v1")!, transport: transport,
                  tokenProvider: { token }, sleep: { slept($0) }, onUnauthorized: onUnauthorized)
    }

    func testSendsTheBearerTokenAndDecodesSnakeCase() async throws {
        let transport = StubTransport([.ok(#"{"full_name":"Ana"}"#)])

        let me: Me = try await client(transport).send(.get("/me"))

        XCTAssertEqual(me, Me(fullName: "Ana"))
        XCTAssertEqual(transport.requests[0].value(forHTTPHeaderField: "Authorization"), "Bearer abc")
        XCTAssertEqual(transport.requests[0].url?.absoluteString, "https://api.test/v1/me")
    }

    func testBuildsQueryItems() async throws {
        let transport = StubTransport([.ok()])

        _ = try await client(transport).sendData(.get("/clients", query: ["limit": "25"]))

        XCTAssertEqual(transport.requests[0].url?.absoluteString, "https://api.test/v1/clients?limit=25")
    }

    func testMapsStatusCodesToErrors() async {
        let cases: [(Int, APIError)] = [(401, .unauthorized), (403, .forbidden), (404, .notFound)]
        for (status, expected) in cases {
            let transport = StubTransport([.ok("{}", status: status)])
            do {
                _ = try await client(transport).sendData(.get("/x"))
                XCTFail("expected an error for \(status)")
            } catch {
                XCTAssertEqual(error as? APIError, expected)
            }
        }
    }

    func testReadsTheProblemBodyOfA422() async {
        let body = #"{"type":"t","title":"Unprocessable","status":422,"detail":"A field is not valid.","request_id":"req_1","errors":[{"field":"height_cm","code":"min","message":"too low"}]}"#
        let transport = StubTransport([.ok(body, status: 422)])

        do {
            _ = try await client(transport).sendData(.get("/x"))
            XCTFail("expected an error")
        } catch let APIError.validation(detail, fields) {
            XCTAssertEqual(detail, "A field is not valid.")
            XCTAssertEqual(fields.first?.field, "height_cm")
        } catch {
            XCTFail("wrong error \(error)")
        }
    }

    func testAServerErrorShowsAGenericMessageWithTheRequestId() async {
        let transport = StubTransport([.ok(#"{"status":500,"title":"x","type":"t","request_id":"req_9"}"#, status: 500)])

        do {
            _ = try await client(transport).sendData(.get("/x"))
            XCTFail("expected an error")
        } catch let error as APIError {
            XCTAssertEqual(error, .server(requestId: "req_9"))
            XCTAssertEqual(error.message, "Something went wrong. Try again.")
        } catch {
            XCTFail("wrong error")
        }
    }

    func testNoConnectionIsANetworkError() async {
        let transport = StubTransport([.failure(URLError(.notConnectedToInternet))])

        do {
            _ = try await client(transport).sendData(.get("/x"))
            XCTFail("expected an error")
        } catch {
            XCTAssertEqual(error as? APIError, .network)
        }
    }

    func testAutomaticallyRetriesA429AfterRetryAfter() async throws {
        let transport = StubTransport([.ok("{}", status: 429, headers: ["Retry-After": "2"]), .ok(#"{"full_name":"Ana"}"#)])
        var waits: [TimeInterval] = []

        let me: Me = try await client(transport, slept: { waits.append($0) }).send(.get("/me"))

        XCTAssertEqual(me.fullName, "Ana")
        XCTAssertEqual(waits, [2])
        XCTAssertEqual(transport.requests.count, 2)
    }

    func testGivesUpAfterRepeated429s() async {
        let limited = StubTransport.Reply.ok("{}", status: 429, headers: ["Retry-After": "1"])
        let transport = StubTransport([limited, limited, limited])

        do {
            _ = try await client(transport).sendData(.get("/x"))
            XCTFail("expected an error")
        } catch let error as APIError {
            XCTAssertEqual(error, .rateLimited(retryAfter: 1))
            XCTAssertEqual(error.message, "Too many requests, try again in a moment")
        } catch {
            XCTFail("wrong error")
        }
        XCTAssertEqual(transport.requests.count, 3)
    }

    func testA401SignsTheUserOut() async {
        let transport = StubTransport([.ok("{}", status: 401)])
        var signedOut = false

        _ = try? await client(transport, onUnauthorized: { signedOut = true }).sendData(.get("/x"))

        XCTAssertTrue(signedOut)
    }
}
