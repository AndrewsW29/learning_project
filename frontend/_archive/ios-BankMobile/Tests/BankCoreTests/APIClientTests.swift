import XCTest
#if canImport(FoundationNetworking)
import FoundationNetworking
#endif
@testable import BankCore

final class APIClientTests: XCTestCase {
    func testSuccessDecodesBodyAndBuildsURL() async throws {
        let (api, transport) = makeAPI([.response(status: 200, body: "[\(clientJSON)]")])
        let clients = try await api.send([ClientDTO].self, method: .get, path: "/api/clientes")
        XCTAssertEqual(clients.count, 1)
        XCTAssertEqual(transport.requests.first?.url?.absoluteString, "http://gateway:89/api/clientes")
        XCTAssertEqual(transport.requests.first?.httpMethod, "GET")
    }

    func testQueryItemsAreAppended() async throws {
        let (api, transport) = makeAPI([.response(status: 200, body: clientJSON)])
        _ = try await api.send(ClientDTO.self, method: .get, path: "/api/clientes/",
                               query: [URLQueryItem(name: "identificacion", value: "1234")])
        XCTAssertEqual(transport.requests.first?.url?.absoluteString,
                       "http://gateway:89/api/clientes/?identificacion=1234")
    }

    func testBadRequestSurfacesBackendMessage() async {
        let (api, _) = makeAPI([.response(status: 400, body: #"{"mensaje":"Saldo no disponible"}"#)])
        do {
            _ = try await api.send(ClientDTO.self, method: .get, path: "/x")
            XCTFail("expected error")
        } catch {
            XCTAssertEqual(error as? UIError, .validation("Saldo no disponible"))
        }
    }

    func testGatewayFailuresMapToServiceUnavailable() async {
        for status in [502, 503, 504] {
            let (api, _) = makeAPI([.response(status: status, body: "")])
            do {
                _ = try await api.send(ClientDTO.self, method: .get, path: "/x")
                XCTFail("expected error")
            } catch {
                XCTAssertEqual(error as? UIError, .serviceUnavailable)
            }
        }
    }

    func testOfflineMapsToNetwork() async {
        let (api, _) = makeAPI([.failure(URLError(.notConnectedToInternet))])
        do {
            _ = try await api.send(ClientDTO.self, method: .get, path: "/x")
            XCTFail("expected error")
        } catch {
            XCTAssertEqual(error as? UIError, .network)
        }
    }

    func testServerErrorMapsToUnknown() async {
        let (api, _) = makeAPI([.response(status: 500, body: "")])
        do {
            _ = try await api.send(ClientDTO.self, method: .get, path: "/x")
            XCTFail("expected error")
        } catch {
            guard case .unknown = error as? UIError else { return XCTFail("expected unknown") }
        }
    }

    func testTrailingSlashInBaseURLIsTrimmed() {
        let api = APIClient(baseURL: "http://gateway:89/", transport: StubTransport([]))
        XCTAssertEqual(api.baseURL, "http://gateway:89")
    }
}
